package ar.edu.dai.robotmonitor.domain

/** Modelo propio de la app: la UI no conoce ni el DTO de red ni la Entity de Room. */
data class Robot(
    val id: String,
    val name: String,
    val sector: String,
    val battery: Int,
    val status: String,
    val updatedAt: Long
)
