package ar.edu.dai.robotmonitor.domain

/** Modelo propio de la app: la UI no conoce ni el DTO de red ni la Entity de Room. */
data class Robot(
    val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
) {
    /** Condición crítica: estado ERROR o batería estrictamente menor al 20 %. */
    val esCritico: Boolean get() = status == "ERROR" || battery < BATERIA_MINIMA
}

const val BATERIA_MINIMA = 20

/**
 * Última flota válida guardada en el dispositivo.
 * [vaciaConfirmada] es true solo si el servidor respondió con éxito una lista vacía;
 * una tabla vacía porque nunca hubo una consulta exitosa NO es una flota vacía.
 */
data class Flota(val robots: List<Robot>, val vaciaConfirmada: Boolean)
