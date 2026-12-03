package space.jacksonmonteiro.ourspace.features.timers.domain

/** Indica qual configuração impede que o alarme seja entregue. */
internal enum class TimerAccessEnum {
    Ready, ExactAlarms, Notifications
}