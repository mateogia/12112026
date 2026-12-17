package ar.edu.dai.robotmonitor.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ar.edu.dai.robotmonitor.data.OperatorRepository
import ar.edu.dai.robotmonitor.data.RobotRepository
import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.mock.MockSettings
import ar.edu.dai.robotmonitor.remote.ApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RobotViewModel(
    private val robotRepository: RobotRepository,
    private val operatorRepository: OperatorRepository
) : ViewModel() {

    private data class Consulta(val cargando: Boolean = false, val mensaje: String = "Sin información")

    private val robots = MutableStateFlow(emptyList<Robot>())
    private val consulta = MutableStateFlow(Consulta())
    private val resultado = MutableStateFlow("Sin solicitudes")

    private val _busqueda = MutableStateFlow("")
    val busqueda: StateFlow<String> = _busqueda.asStateFlow()

    private val _operador = MutableStateFlow(OperadorUiState())
    val operador: StateFlow<OperadorUiState> = _operador.asStateFlow()

    val uiState: StateFlow<RobotsUiState> = combine(
        robots, consulta, busqueda, resultado
    ) { robots, consulta, busqueda, resultado ->
        RobotsUiState(
            robots = robots.filter {
                it.name.contains(busqueda, ignoreCase = true) ||
                    it.id.contains(busqueda, ignoreCase = true)
            },
            actualizando = consulta.cargando,
            mensaje = consulta.mensaje,
            resultado = resultado
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RobotsUiState())

    // Carga inicial: una vez por ViewModel. No se repite al recomponer ni al rotar.
    init { actualizar() }

    fun actualizar() {
        if (consulta.value.cargando) return
        consulta.value = consulta.value.copy(cargando = true)
        viewModelScope.launch {
            try {
                robots.value = robotRepository.obtenerFlota()
                consulta.value = Consulta(mensaje = "Consulta finalizada")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                robots.value = emptyList()
                consulta.value = Consulta(mensaje = "Sin robots")
            }
        }
    }

    fun buscar(texto: String) { _busqueda.value = texto }

    fun consultarOperador() {
        if (_operador.value.cargando) return
        _operador.value = OperadorUiState(cargando = true, mensaje = "Consultando operador...")
        viewModelScope.launch {
            _operador.value = OperadorUiState(mensaje = operatorRepository.consultar())
        }
    }

    fun solicitar(id: String) {
        viewModelScope.launch {
            resultado.value = "Enviando solicitud..."
            resultado.value = try {
                if (robotRepository.solicitarOperacion(id)) "Operación completada" else "Solicitud rechazada"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Solicitud rechazada"
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val client = ApiClient(MockSettings(app))
                RobotViewModel(
                    RobotRepository(client.api),
                    OperatorRepository(client)
                )
            }
        }
    }
}
