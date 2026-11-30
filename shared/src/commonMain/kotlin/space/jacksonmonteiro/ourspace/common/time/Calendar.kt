package space.jacksonmonteiro.ourspace.common.time

/** Formata a data civil corrente no fuso informado como `yyyy-MM-dd`. */
internal expect fun todayIn(timeZone: String): String

/** Retorna o fuso sugerido pelo dispositivo para a criação de um espaço. */
internal expect fun deviceTimeZone(): String
