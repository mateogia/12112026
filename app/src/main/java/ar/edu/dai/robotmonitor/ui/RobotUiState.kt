package ar.edu.dai.robotmonitor.ui

import ar.edu.dai.robotmonitor.domain.Robot

data class RobotsUiState(
    val robots: List<Robot> = emptyList(),
    val actualizando: Boolean = false,
    val mensaje: String = "Sin información",
    val resultado: String = "Sin solicitudes"
)

data class OperadorUiState(
    val cargando: Boolean = false,
    val mensaje: String = "Sin consulta"
)
