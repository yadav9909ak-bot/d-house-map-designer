package com.example.geometry

import com.example.model.FloorPlanData
import com.example.model.PlotSpec
import com.example.model.SolvedPlotGeometry

/**
 * Facade for automatic floor layout generation backed by [SmartSpacePlanner].
 * Automatically determines the maximum feasible practical room count from plot dimensions
 * while guaranteeing clear MAIN GATE -> MAIN ENTRANCE -> Passage circulation to every room.
 */
object SmartLayoutGenerator {

    fun generateDefaultFloor(
        floorIndex: Int,
        plot: PlotSpec,
        solved: SolvedPlotGeometry = PlotGeometrySolver.solve(plot),
        wallThicknessInches: Float = 9f,
        mirrorHorizontal: Boolean = false
    ): FloorPlanData {
        return SmartSpacePlanner.planFloor(
            floorIndex = floorIndex,
            plot = plot,
            solved = solved,
            wallThicknessInches = wallThicknessInches,
            mirrorHorizontal = mirrorHorizontal
        ).floor
    }
}
