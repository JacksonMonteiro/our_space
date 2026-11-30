package space.jacksonmonteiro.ourspace.common.presentation

/** Estado de uma operação enviada ao servidor para exibição nos componentes de formulário. */
internal data class OperationState(val busy: Boolean = false, val error: String? = null)
