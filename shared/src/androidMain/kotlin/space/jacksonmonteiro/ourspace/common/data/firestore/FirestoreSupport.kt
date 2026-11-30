package space.jacksonmonteiro.ourspace.common.data.firestore

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import space.jacksonmonteiro.ourspace.common.domain.ReadState

/** Observa uma consulta e mapeia cada documento para o modelo de domínio indicado. */
internal fun <T> Query.observeDocuments(map: (DocumentSnapshot) -> T): Flow<ReadState<List<T>>> =
    observeRegistration { emit ->
        addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            emit(when {
                error != null -> error.toReadState()
                snapshot == null || snapshot.metadata.isFromCache || snapshot.metadata.hasPendingWrites() -> ReadState.Offline
                else -> ReadState.Ready(snapshot.documents.map(map))
            })
        }
    }

/** Mantém um listener ativo somente enquanto a coleta do fluxo estiver em uso. */
internal fun <T> observeRegistration(register: ((ReadState<T>) -> Unit) -> ListenerRegistration): Flow<ReadState<T>> =
    callbackFlow {
        trySend(ReadState.Loading)
        val registration = register { trySend(it) }
        awaitClose { registration.remove() }
    }

/** Converte falhas de consulta Firestore para estados que a apresentação entende. */
internal fun FirebaseFirestoreException.toReadState() = when (code) {
    FirebaseFirestoreException.Code.PERMISSION_DENIED -> ReadState.Denied
    FirebaseFirestoreException.Code.UNAVAILABLE -> ReadState.Offline
    else -> ReadState.Failed
}

/** Converte falhas de gravação em mensagens adequadas à interface. */
internal suspend fun <T> firestoreWrite(
    denied: String = "Você não tem permissão para essa operação.",
    operation: suspend () -> T,
): T = try {
    operation()
} catch (failure: FirebaseFirestoreException) {
    val message = when (failure.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> denied
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> "Conecte-se à internet e tente novamente."
        else -> "Não foi possível confirmar a operação. Tente novamente."
    }
    throw IllegalStateException(message, failure)
}
