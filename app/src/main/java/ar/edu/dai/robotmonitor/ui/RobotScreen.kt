package ar.edu.dai.robotmonitor.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.dai.robotmonitor.domain.EstadoSolicitud

/** Solo dibuja el estado y avisa acciones: no conoce Retrofit ni Room. */
@Composable
fun RobotScreen(viewModel: RobotViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filtro by viewModel.filtro.collectAsStateWithLifecycle()
    val operador by viewModel.operador.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text("Robot Operations Monitor", style = MaterialTheme.typography.headlineSmall)
                Text("DAI · Proyecto base", style = MaterialTheme.typography.labelMedium)
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("Operador", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = viewModel::consultarOperador,
                            enabled = !operador.cargando) { Text("Consultar operador") }
                        if (operador.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(operador.mensaje, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                OutlinedTextField(value = filtro.busqueda, onValueChange = viewModel::buscar,
                    label = { Text("Buscar por nombre o ID") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !filtro.soloCriticos,
                        onClick = { viewModel.mostrarSoloCriticos(false) },
                        label = { Text("Todos") })
                    FilterChip(selected = filtro.soloCriticos,
                        onClick = { viewModel.mostrarSoloCriticos(true) },
                        label = { Text("Críticos") })
                }
            }
            item {
                Button(onClick = viewModel::actualizar, enabled = !state.actualizando,
                    modifier = Modifier.fillMaxWidth()) { Text("Actualizar") }
                if (state.actualizando) LinearProgressIndicator(Modifier.fillMaxWidth())
                EstadoFlotaTexto(state.flota)
            }
            item { Text("Robots: ${state.robots.size}", style = MaterialTheme.typography.titleMedium) }
            items(state.robots, key = { it.robot.id }) { item ->
                RobotCard(item, onOperation = { viewModel.solicitar(item.robot.id) })
            }
        }
    }
}

@Composable
private fun EstadoFlotaTexto(flota: EstadoFlota) {
    val (texto, esError) = when (flota) {
        EstadoFlota.CargaInicial -> "Cargando la flota por primera vez..." to false
        is EstadoFlota.ErrorSinDatos -> "${flota.mensaje}. Todavía no hay datos guardados." to true
        is EstadoFlota.VaciaConfirmada ->
            if (flota.error == null) "El servidor confirmó que la flota está vacía." to false
            else "${flota.error}. La última flota confirmada estaba vacía." to true
        is EstadoFlota.ConDatos ->
            if (flota.error == null) "Mostrando la última flota recibida." to false
            else "${flota.error}. Se muestran los últimos datos guardados." to true
    }
    Text(texto, style = MaterialTheme.typography.bodyMedium,
        color = if (esError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun RobotCard(item: RobotUi, onOperation: () -> Unit) {
    val robot = item.robot
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("${robot.id} · ${robot.name}", style = MaterialTheme.typography.titleMedium)
            Text("Sector: ${robot.sector}")
            Text("Batería: ${robot.battery}% · Estado: ${robot.status}")
            LinearProgressIndicator(progress = (robot.battery / 100f).coerceIn(0f, 1f),
                modifier = Modifier.fillMaxWidth())
            Text("Antigüedad: ${item.antiguedadSegundos}s", style = MaterialTheme.typography.bodySmall)
            Button(onClick = onOperation, enabled = item.motivoBloqueo == null,
                modifier = Modifier.fillMaxWidth()) {
                Text("Solicitar operación")
            }
            item.motivoBloqueo?.let {
                Text("No se puede solicitar: $it.", style = MaterialTheme.typography.bodySmall)
            }
            item.solicitud?.let {
                Text(textoSolicitud(it), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun textoSolicitud(solicitud: EstadoSolicitud): String = when (solicitud) {
    EstadoSolicitud.EnCurso -> "Solicitud en curso..."
    EstadoSolicitud.Aceptada -> "Solicitud aceptada. No confirma que el robot la haya ejecutado."
    EstadoSolicitud.Rechazada -> "Solicitud rechazada por el gateway."
    EstadoSolicitud.Desconocida -> "Resultado desconocido: no llegó la respuesta. No se reenvía sola."
    is EstadoSolicitud.NoEnviada -> "Solicitud no enviada: ${solicitud.motivo}."
}
