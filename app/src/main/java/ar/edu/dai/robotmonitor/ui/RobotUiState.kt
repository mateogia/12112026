package ar.edu.dai.robotmonitor.ui

import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.Robot

/** Las cuatro situaciones de la flota que la pantalla tiene que distinguir. */
sealed interface EstadoFlota {
    data object CargaInicial : EstadoFlota
    data class ErrorSinDatos(val mensaje: String) : EstadoFlota
    /** [error] no nulo: la última consulta falló y se muestra lo guardado en Room. */
    data class VaciaConfirmada(val error: String?) : EstadoFlota
    data class ConDatos(val error: String?) : EstadoFlota
}

data class Filtro(val busqueda: String = "", val soloCriticos: Boolean = false)

data class RobotUi(
    val robot: Robot,
    val antiguedadSegundos: Long,
    /** null: se puede solicitar. */
    val motivoBloqueo: String?,
    val solicitud: EstadoSolicitud?
)

data class RobotsUiState(
    val flota: EstadoFlota = EstadoFlota.CargaInicial,
    val robots: List<RobotUi> = emptyList(),
    val actualizando: Boolean = false
)

data class OperadorUiState(
    val cargando: Boolean = false,
    val mensaje: String = "Sin consulta"
)
