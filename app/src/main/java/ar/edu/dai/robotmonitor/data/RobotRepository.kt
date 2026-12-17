package ar.edu.dai.robotmonitor.data

import ar.edu.dai.robotmonitor.domain.Robot
import ar.edu.dai.robotmonitor.remote.RobotApi
import ar.edu.dai.robotmonitor.remote.RobotDto

/** Único punto de acceso a los datos de la flota. */
class RobotRepository(private val api: RobotApi) {
    suspend fun obtenerFlota(): List<Robot> = api.obtenerRobots().map { it.aDominio() }

    suspend fun solicitarOperacion(id: String): Boolean = api.solicitarOperacion(id).accepted
}

private fun RobotDto.aDominio() = Robot(id, name, sector, battery, status, updatedAt)
