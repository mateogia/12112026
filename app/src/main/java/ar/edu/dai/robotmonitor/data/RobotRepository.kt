package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.EstadoSolicitud
import ar.edu.dai.robotmonitor.domain.Flota
import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.domain.motivoBloqueo
import ar.edu.dai.robotmonitor.local.RobotDao
import ar.edu.dai.robotmonitor.local.RobotEntity
import ar.edu.dai.robotmonitor.remote.RobotApi
import ar.edu.dai.robotmonitor.remote.RobotDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import retrofit2.HttpException
import java.io.IOException

sealed interface ResultadoConsulta {
    data object Exito : ResultadoConsulta
    data class Error(val mensaje: String) : ResultadoConsulta
}

/** Único punto de acceso a la flota: Retrofit trae, Room guarda y la UI observa Room. */
class RobotRepository(private val api: RobotApi, private val dao: RobotDao) {

    fun observarFlota(): Flow<Flota> =
        combine(dao.observarTodos(), dao.observarSincronizacion()) { robots, sincronizacion ->
            Flota(
                robots = robots.map { it.aDominio() },
                vaciaConfirmada = robots.isEmpty() && sincronizacion?.cantidad == 0
            )
        }

    /** Solo escribe en Room si la consulta fue exitosa. Ante un error no toca nada. */
    suspend fun actualizar(): ResultadoConsulta = try {
        dao.reemplazarFlota(api.obtenerRobots().map { it.aEntity() })
        ResultadoConsulta.Exito
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        ResultadoConsulta.Error("El servidor respondió con error ${e.code()}")
    } catch (e: IOException) {
        ResultadoConsulta.Error("No hay comunicación con el servidor")
    } catch (e: Exception) {
        ResultadoConsulta.Error("No se pudo procesar la respuesta")
    }

    /** Vuelve a validar con el dato actual de Room: no alcanza con que el botón esté habilitado. */
    suspend fun solicitarOperacion(id: String): EstadoSolicitud = try {
        val robot = dao.obtener(id)?.aDominio()
        val motivo = if (robot == null) "el robot ya no está en la flota"
        else motivoBloqueo(robot, solicitudEnCurso = false, ahora = System.currentTimeMillis())
        when {
            motivo != null -> EstadoSolicitud.NoEnviada(motivo)
            api.solicitarOperacion(id).accepted -> EstadoSolicitud.Aceptada
            else -> EstadoSolicitud.Rechazada
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        EstadoSolicitud.Desconocida
    }
}

private fun RobotDto.aEntity() = RobotEntity(id, name, sector, battery, status, updatedAt)
private fun RobotEntity.aDominio() = Robot(id, name, sector, battery, status, updatedAt)
