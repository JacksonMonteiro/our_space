package space.jacksonmonteiro.ourspace.features.spaces.domain

import kotlinx.coroutines.flow.Flow
import space.jacksonmonteiro.ourspace.common.domain.ReadState

/** Resumo de um espaço associado à conta. */
internal data class Space(val id: String, val name: String, val timeZone: String)

/** Associação visível aos participantes do espaço. */
internal data class Member(val uid: String, val admin: Boolean, val name: String?)

/** Metadados mínimos de um convite, acessíveis pelo token em uma sessão autenticada. */
internal data class SpaceInvite(val spaceId: String, val available: Boolean)

/** Consultas e operações de espaços, membros e convites. */
internal interface SpaceRepository {
    /** Observa os espaços associados à conta em uma sessão confirmada. */
    fun spaces(uid: String): Flow<ReadState<List<Space>>>

    /** Observa os dados ativos de um espaço pelo identificador. */
    fun space(id: String): Flow<ReadState<Space>>

    /** Observa membros e seus papéis no espaço. */
    fun members(id: String): Flow<ReadState<List<Member>>>

    /** Acompanha o convite indicado sem expor seus campos de armazenamento. */
    fun invite(token: String): Flow<ReadState<SpaceInvite>>

    /** Cria o espaço, registra a conta como administradora e retorna o identificador. */
    suspend fun createSpace(uid: String, name: String, pin: String, timeZone: String): String

    /** Emite um token de uso único para o espaço. */
    suspend fun createInvite(uid: String, spaceId: String): String

    /** Invalida um convite pendente do espaço. */
    suspend fun revokeInvite(spaceId: String, token: String)

    /** Confirma o PIN e registra a associação, retornando o ID do espaço. */
    suspend fun acceptInvite(uid: String, token: String, pin: String): String

    /** Executa uma operação de espaço ainda mantida no callable do piloto. */
    suspend fun command(action: String, fields: Map<String, Any>): Map<String, String>
}
