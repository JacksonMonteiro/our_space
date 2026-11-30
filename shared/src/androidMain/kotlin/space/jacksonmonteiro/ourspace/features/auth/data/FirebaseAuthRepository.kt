package space.jacksonmonteiro.ourspace.features.auth.data

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import space.jacksonmonteiro.ourspace.features.auth.domain.AuthRepository
import space.jacksonmonteiro.ourspace.features.auth.domain.Session

/** Adapta o listener de sessão e as operações do SDK Android. */
internal class FirebaseAuthRepository(private val auth: FirebaseAuth) : AuthRepository {
    override val session = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.let { user -> Session(user.uid) }) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /** Autentica uma conta do piloto sem expor erros internos do SDK. */
    override suspend fun signIn(email: String, password: String) {
        try {
            auth.signInWithEmailAndPassword(email, password).awaitResult()
        } catch (_: FirebaseNetworkException) {
            error("Conecte-se à internet e tente novamente.")
        } catch (_: com.google.firebase.auth.FirebaseAuthException) {
            error("Não foi possível entrar com esse e-mail e senha.")
        }
    }

    override fun signOut() = auth.signOut()
}

/** Aguarda uma operação do Firebase sem bloquear a interface. */
internal suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { result ->
        when {
            result.isCanceled -> continuation.cancel()
            result.isSuccessful -> continuation.resume(result.result)
            else -> continuation.resumeWithException(result.exception ?: IllegalStateException("Operação indisponível."))
        }
    }
}
