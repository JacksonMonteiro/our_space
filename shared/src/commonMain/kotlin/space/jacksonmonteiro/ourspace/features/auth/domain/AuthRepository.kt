package space.jacksonmonteiro.ourspace.features.auth.domain

import kotlinx.coroutines.flow.Flow

/** Sessão da conta, identificada pelo UID do Firebase. */
internal data class Session(val uid: String)

/** Contrato de autenticação das contas provisionadas. */
internal interface AuthRepository {
    val session: Flow<Session?>
    suspend fun signIn(email: String, password: String)
    fun signOut()
}
