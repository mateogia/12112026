package ar.edu.dai.robotmonitor.domain

const val ANTIGUEDAD_MAXIMA_MS = 30_000L

/** Situación de la última solicitud hecha a un robot. */
sealed interface EstadoSolicitud {
    data object EnCurso : EstadoSolicitud
    /** El gateway la aceptó; no demuestra que el robot la haya ejecutado. */
    data object Aceptada : EstadoSolicitud
    /** El gateway respondió explícitamente que no. */
    data object Rechazada : EstadoSolicitud
    /** Se envió pero no llegó una respuesta: no se sabe si fue aceptada. No se reenvía sola. */
    data object Desconocida : EstadoSolicitud
    /** No cumplía las reglas al procesar la acción, así que nunca salió del dispositivo. */
    data class NoEnviada(val motivo: String) : EstadoSolicitud
}

/**
 * Reglas para iniciar una solicitud. Devuelve null si está permitida o el motivo si no.
 * Es la misma función para el botón y para el procesamiento de la acción.
 */
fun motivoBloqueo(robot: Robot, solicitudEnCurso: Boolean, ahora: Long): String? {
    val motivos = listOfNotNull(
        "hay una solicitud en curso".takeIf { solicitudEnCurso },
        "el estado es ${robot.status}, no IDLE".takeIf { robot.status != "IDLE" },
        "la batería es menor al $BATERIA_MINIMA%".takeIf { robot.battery < BATERIA_MINIMA },
        "la telemetría tiene más de 30 s".takeIf { ahora - robot.updatedAt > ANTIGUEDAD_MAXIMA_MS }
    )
    return motivos.takeIf { it.isNotEmpty() }?.joinToString("; ")
}
