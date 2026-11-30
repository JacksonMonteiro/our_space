package space.jacksonmonteiro.ourspace.features.spaces.data

import android.util.Base64
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import java.security.SecureRandom
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import space.jacksonmonteiro.ourspace.common.data.firestore.firestoreWrite
import space.jacksonmonteiro.ourspace.common.data.firestore.observeRegistration
import space.jacksonmonteiro.ourspace.common.data.firestore.observeDocuments
import space.jacksonmonteiro.ourspace.common.data.firestore.toReadState
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.features.auth.data.awaitResult
import space.jacksonmonteiro.ourspace.features.spaces.domain.*

/** Implementa consultas e operações de espaços usando Firebase no Android. */
internal class FirestoreSpaceRepository(
    private val db: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : SpaceRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun spaces(uid: String): Flow<ReadState<List<Space>>> =
        db.collection("users").document(uid).collection("memberships").observeDocuments { it.id }
            .flatMapLatest { index ->
                when (index) {
                    is ReadState.Ready -> if (index.value.isEmpty()) flowOf(ReadState.Ready(emptyList()))
                    else combine(index.value.map(::space)) { results ->
                        when {
                            results.any { it == ReadState.Offline } -> ReadState.Offline
                            results.any { it == ReadState.Failed } -> ReadState.Failed
                            else -> ReadState.Ready(results.mapNotNull { (it as? ReadState.Ready)?.value }.sortedBy { it.name })
                        }
                    }
                    ReadState.Denied -> flowOf(ReadState.Denied)
                    ReadState.Offline -> flowOf(ReadState.Offline)
                    ReadState.Failed -> flowOf(ReadState.Failed)
                    ReadState.Loading -> flowOf(ReadState.Loading)
                }
            }

    override fun space(id: String): Flow<ReadState<Space>> = observeRegistration { emit ->
        ref(id).addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
            emit(when {
                error != null -> error.toReadState()
                doc == null || doc.metadata.isFromCache -> ReadState.Offline
                !doc.exists() || doc.getString("status") != "active" -> ReadState.Denied
                else -> ReadState.Ready(Space(doc.id, doc.getString("name").orEmpty(), doc.getString("timeZone") ?: "UTC"))
            })
        }
    }

    override fun members(id: String) = ref(id).collection("members").observeDocuments {
        Member(it.id, it.getString("role") in listOf("owner", "admin"), it.getString("displayName"))
    }
    override suspend fun createSpace(uid: String, name: String, pin: String, timeZone: String): String {
        require(name.trim().length in 1..120) { "Informe um nome de até 120 caracteres." }
        validatePin(pin)
        val space = db.collection("spaces").document()
        val stamp = FieldValue.serverTimestamp()
        return firestoreWrite {
            db.runTransaction { transaction ->
                transaction.set(space, mapOf(
                    "name" to name.trim(), "pin" to pin, "timeZone" to timeZone,
                    "status" to "active", "createdByUid" to uid, "createdAt" to stamp, "updatedAt" to stamp,
                ))
                transaction.set(space.collection("members").document(uid), mapOf("role" to "admin", "joinedAt" to stamp))
                transaction.set(index(uid, space.id), mapOf("joinedAt" to stamp))
                space.id
            }.awaitResult()
        }
    }

    override fun invite(token: String): Flow<ReadState<SpaceInvite>> = observeRegistration { emit ->
        inviteRef(token).addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
            emit(when {
                error != null -> error.toReadState()
                doc == null || doc.metadata.isFromCache || doc.metadata.hasPendingWrites() -> ReadState.Offline
                !doc.exists() -> ReadState.Denied
                else -> ReadState.Ready(SpaceInvite(doc.getString("spaceId").orEmpty(), doc.isAvailable()))
            })
        }
    }

    override suspend fun createInvite(uid: String, spaceId: String): String = firestoreWrite {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val token = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val invite = inviteRef(token)
        db.runTransaction { transaction ->
            transaction.set(invite, mapOf(
                "spaceId" to spaceId, "createdByUid" to uid, "createdAt" to FieldValue.serverTimestamp(),
                "revokedAt" to null, "acceptedAt" to null, "acceptedByUid" to null,
            ))
            token
        }.awaitResult()
    }

    override suspend fun revokeInvite(spaceId: String, token: String): Unit = firestoreWrite {
        val invite = inviteRef(token)
        db.runTransaction { transaction ->
            val doc = transaction.get(invite)
            check(doc.getString("spaceId") == spaceId && doc.isAvailable()) { "Este convite está indisponível." }
            transaction.update(invite, "revokedAt", FieldValue.serverTimestamp())
            Unit
        }.awaitResult()
    }

    override suspend fun acceptInvite(uid: String, token: String, pin: String): String {
        validatePin(pin)
        val invite = inviteRef(token)
        val proof = invite.collection("acceptance").document(uid)
        val result = firestoreWrite("PIN incorreto ou convite indisponível.") {
            db.runTransaction { transaction ->
                val doc = transaction.get(invite)
                val spaceId = checkNotNull(doc.getString("spaceId")) { "Este convite está indisponível." }
                val member = ref(spaceId).collection("members").document(uid)
                if (transaction.get(member).exists()) return@runTransaction spaceId
                check(doc.isAvailable()) { "Este convite está indisponível." }
                val stamp = FieldValue.serverTimestamp()
                transaction.set(proof, mapOf("pin" to pin))
                transaction.update(invite, mapOf("acceptedByUid" to uid, "acceptedAt" to stamp))
                transaction.set(member, mapOf("role" to "member", "joinedAt" to stamp, "sourceInvite" to token))
                transaction.set(index(uid, spaceId), mapOf("joinedAt" to stamp, "sourceInvite" to token))
                spaceId
            }.awaitResult()
        }
        // A remoção é independente do aceite já confirmado e não bloqueia a navegação.
        proof.delete()
        return result
    }

    private fun index(uid: String, space: String) =
        db.collection("users").document(uid).collection("memberships").document(space)

    private fun inviteRef(token: String) = db.collection("invites").document(token.also {
        require(Regex("[A-Za-z0-9_-]{43}").matches(it)) { "Link de convite inválido." }
    })

    private fun DocumentSnapshot.isAvailable() =
        (getTimestamp("createdAt")?.toDate()?.time?.plus(86_400_000) ?: 0L) > System.currentTimeMillis() &&
            getTimestamp("revokedAt") == null && getString("acceptedByUid") == null

    private fun validatePin(pin: String) {
        require(Regex("[0-9]{6}").matches(pin)) { "Informe um PIN de seis dígitos." }
    }

    /** Converte falhas do callable em mensagens de operação. */
    override suspend fun command(action: String, fields: Map<String, Any>): Map<String, String> {
        try {
            val payload = functions.getHttpsCallable("spaceCommand")
                .call(fields + ("action" to action)).awaitResult().data as? Map<*, *> ?: return emptyMap()
            return payload.entries.mapNotNull { (key, value) ->
                if (key is String && value is String) key to value else null
            }.toMap()
        } catch (error: FirebaseFunctionsException) {
            throw IllegalStateException(
                when (error.code) {
                    FirebaseFunctionsException.Code.UNAVAILABLE -> "Conecte-se à internet e tente novamente."
                    FirebaseFunctionsException.Code.INTERNAL,
                    FirebaseFunctionsException.Code.NOT_FOUND -> "O serviço está indisponível."
                    else -> error.message ?: "Não foi possível concluir a operação."
                },
                error,
            )
        }
    }
    private fun ref(id: String) = db.collection("spaces").document(id)
}
