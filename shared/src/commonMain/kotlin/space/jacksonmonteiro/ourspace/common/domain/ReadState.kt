package space.jacksonmonteiro.ourspace.common.domain

/** Resultado observável de uma leitura, distinguindo dados confirmados de estados sem dados. */
internal sealed interface ReadState<out T> {
    data object Loading : ReadState<Nothing>
    data class Ready<T>(val value: T) : ReadState<T>
    data object Offline : ReadState<Nothing>
    data object Denied : ReadState<Nothing>
    data object Failed : ReadState<Nothing>
}
