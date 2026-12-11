package com.example.data

import com.example.geometry.PlotGeometrySolver
import com.example.geometry.SmartLayoutGenerator
import com.example.model.BuildingStyle
import com.example.model.HouseProject
import com.example.model.PlotShapeMode
import com.example.model.PlotSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HouseProjectRepository(private val dao: HouseProjectDao) {

    val savedProjects: Flow<List<HouseProject>> = dao.getAllProjects().map { list ->
        list.map { entity ->
            ProjectJsonCodec.decode(entity.id, entity.payloadJson, entity.name)
        }
    }

    suspend fun ensureStarterProject(): HouseProject {
        val count = dao.count()
        if (count == 0) {
            val plot = PlotSpec(
                shapeMode = PlotShapeMode.RECTANGULAR,
                frontFt = 30f,
                backFt = 30f,
                leftFt = 40f,
                rightFt = 40f,
                diagonalAcFt = 50f,
                cornerAngleADeg = 90f
            )
            val ground = SmartLayoutGenerator.generateDefaultFloor(0, plot)
            val first = SmartLayoutGenerator.generateDefaultFloor(1, plot)
            val starter = HouseProject(
                id = 0L,
                name = "Duplex Villa 30×40",
                plot = plot,
                style = BuildingStyle(),
                floors = listOf(ground, first),
                updatedAt = System.currentTimeMillis()
            )
            val newId = saveProject(starter)
            return starter.copy(id = newId)
        }
        val latestEntity = dao.getLatestProject()
        if (latestEntity != null) {
            val decoded = ProjectJsonCodec.decode(latestEntity.id, latestEntity.payloadJson, latestEntity.name)
            // Upgrade unmodified legacy starter plan to the intelligent space-planned layout with Passage, Utility & Store
            val hasPassage = decoded.floors.firstOrNull()?.rooms?.any { it.type == com.example.model.RoomType.PASSAGE } == true
            val hasUtility = decoded.floors.firstOrNull()?.rooms?.any { it.type == com.example.model.RoomType.UTILITY } == true
            if (count == 1 && decoded.name == "Duplex Villa 30×40" && (!hasPassage || !hasUtility)) {
                val upgradedFloors = decoded.floors.map { fl ->
                    SmartLayoutGenerator.generateDefaultFloor(fl.floorIndex, decoded.plot, wallThicknessInches = decoded.style.wallThicknessInches)
                }
                val upgraded = decoded.copy(floors = upgradedFloors, updatedAt = System.currentTimeMillis())
                saveProject(upgraded)
                return upgraded
            }
            return decoded
        }
        val plot = PlotSpec()
        return HouseProject(
            name = "Duplex Villa 30×40",
            plot = plot,
            floors = listOf(SmartLayoutGenerator.generateDefaultFloor(0, plot))
        )
    }

    suspend fun saveProject(project: HouseProject): Long {
        val solved = PlotGeometrySolver.solve(project.plot)
        val now = System.currentTimeMillis()
        val updated = project.copy(updatedAt = now)
        val json = ProjectJsonCodec.encode(updated)
        val entity = HouseProjectEntity(
            id = updated.id,
            name = updated.name.ifBlank { "Untitled House" },
            areaSqFt = solved.areaSqFt,
            floorCount = updated.floors.size,
            payloadJson = json,
            updatedAt = now
        )
        return dao.upsert(entity)
    }

    suspend fun renameProject(id: Long, newName: String) {
        val existing = dao.getById(id) ?: return
        val decoded = ProjectJsonCodec.decode(existing.id, existing.payloadJson, existing.name)
        val updated = decoded.copy(name = newName.trim().ifBlank { existing.name }, updatedAt = System.currentTimeMillis())
        saveProject(updated)
    }

    suspend fun deleteProject(id: Long) {
        dao.deleteById(id)
    }
}
