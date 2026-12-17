package ar.edu.dai.robotmonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ar.edu.dai.robotmonitor.data.OperatorRepository
import ar.edu.dai.robotmonitor.data.ResultadoConsulta
import ar.edu.dai.robotmonitor.data.RobotRepository
import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.Flota
import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.domain.motivoBloqueo
import ar.edu.dai.robotmonitor.local.RobotDatabase
import ar.edu.dai.robotmonitor.mock.MockSettings
import ar.edu.dai.robotmonitor.remote.ApiClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RobotViewModel(
    private val robotRepository: RobotRepository,
    private val operatorRepository: OperatorRepository
) : ViewModel() {

    private data class Consulta(val cargando: Boolean = false, val error: String? = null)

    private val consulta = MutableStateFlow(Consulta())

    // Última solicitud por robot. Solo en memoria: al morir el proceso se pierde y no se reenvía.
    private val solicitudes = MutableStateFlow<Map<String, EstadoSolicitud>>(emptyMap())

    // Avisa cada segundo para que la antigüedad y el botón se actualicen solos.
    private val reloj = flow {
        while (true) {
            emit(Unit)
            delay(1_000)
        }
    }

    // Vive en el ViewModel: por eso se conserva al rotar.
    private val _filtro = MutableStateFlow(Filtro())
    val filtro: StateFlow<Filtro> = _filtro.asStateFlow()

    private val _operador = MutableStateFlow(OperadorUiState())
    val operador: StateFlow<OperadorUiState> = _operador.asStateFlow()

    val uiState: StateFlow<RobotsUiState> = combine(
        robotRepository.observarFlota(), consulta, filtro, solicitudes, reloj
    ) { flota, consulta, filtro, solicitudes, _ ->
        val ahora = System.currentTimeMillis()
        RobotsUiState(
            flota = estadoFlota(flota, consulta),
            robots = flota.robots.filter {
                (!filtro.soloCriticos || it.esCritico) &&
                    (it.name.contains(filtro.busqueda, ignoreCase = true) ||
                        it.id.contains(filtro.busqueda, ignoreCase = true))
            }.map { robotUi(it, solicitudes[it.id], ahora) },
            actualizando = consulta.cargando
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RobotsUiState())

    // Carga inicial: una vez por ViewModel. No se repite al recomponer ni al rotar.
    init { actualizar() }

    fun actualizar() {
        if (consulta.value.cargando) return
        consulta.value = Consulta(cargando = true)
        viewModelScope.launch {
            val error = when (val respuesta = robotRepository.actualizar()) {
                is ResultadoConsulta.Exito -> null
                is ResultadoConsulta.Error -> respuesta.mensaje
            }
            consulta.value = Consulta(cargando = false, error = error)
        }
    }

    fun buscar(texto: String) { _filtro.update { it.copy(busqueda = texto) } }

    fun mostrarSoloCriticos(activo: Boolean) { _filtro.update { it.copy(soloCriticos = activo) } }

    fun consultarOperador() {
        if (_operador.value.cargando) return
        _operador.value = OperadorUiState(cargando = true, mensaje = "Consultando operador...")
        viewModelScope.launch {
            _operador.value = OperadorUiState(mensaje = operatorRepository.consultar())
        }
    }

    fun solicitar(id: String) {
        // Se marca EnCurso antes de lanzar la corrutina: un segundo toque ya la encuentra.
        if (solicitudes.value[id] == EstadoSolicitud.EnCurso) return
        solicitudes.update { it + (id to EstadoSolicitud.EnCurso) }
        viewModelScope.launch {
            val respuesta = robotRepository.solicitarOperacion(id)
            solicitudes.update { it + (id to respuesta) }
        }
    }

    private fun robotUi(robot: Robot, solicitud: EstadoSolicitud?, ahora: Long) = RobotUi(
        robot = robot,
        antiguedadSegundos = ((ahora - robot.updatedAt) / 1000L).coerceAtLeast(0),
        motivoBloqueo = motivoBloqueo(robot, solicitud == EstadoSolicitud.EnCurso, ahora),
        solicitud = solicitud
    )

    private fun estadoFlota(flota: Flota, consulta: Consulta): EstadoFlota = when {
        flota.robots.isNotEmpty() -> EstadoFlota.ConDatos(consulta.error)
        flota.vaciaConfirmada -> EstadoFlota.VaciaConfirmada(consulta.error)
        consulta.error != null -> EstadoFlota.ErrorSinDatos(consulta.error)
        else -> EstadoFlota.CargaInicial
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val client = ApiClient(MockSettings(app))
                RobotViewModel(
                    RobotRepository(client.api, RobotDatabase.get(app).robotDao()),
                    OperatorRepository(client)
                )
            }
        }
    }
}
