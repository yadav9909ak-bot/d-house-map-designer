package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.export.PdfPlanExporter
import com.example.geometry.PlotGeometrySolver
import com.example.geometry.SmartLayoutGenerator
import com.example.model.AppLanguage
import com.example.model.HouseProject
import com.example.model.PlotSpec
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivitySmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesAndNavigatesAllTabsWithoutCrash() {
        composeRule.waitForIdle()

        // 1. Plot tab renders immediately
        composeRule.onNodeWithTag("plot_preview_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_plot").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_plan").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_3d").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_projects").assertIsDisplayed()

        // Toggle 2D / 3D Plot Preview
        composeRule.onNodeWithTag("toggle_plot_3d_preview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plot_3d_preview_viewport").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_plot_2d_preview").performClick()
        composeRule.waitForIdle()

        // Toggle language EN <-> HI
        composeRule.onNodeWithTag("language_toggle_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("language_toggle_button").performClick()
        composeRule.waitForIdle()

        // Verify Smart Space Planner card & Regenerate / Flip controls on Plot tab
        composeRule.onNodeWithTag("smart_space_plan_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("space_plan_tier_badge").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("space_plan_explanation").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("flip_space_plan_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 2. Switch to 2D Plan tab and verify canvas, routes, validation badge, legend, area plan & library
        composeRule.onNodeWithTag("nav_tab_plan").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floor_plan_2d_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("validation_badge_2d").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_2d_routes").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_2d_highlight").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("open_2d_legend_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("floor_plan_legend_dialog").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_2d_space_plan_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("space_plan_summary_dialog").assertIsDisplayed()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_library_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("lib_cat_doors").assertIsDisplayed()
        composeRule.onNodeWithTag("add_obj_sofa").performClick()
        composeRule.waitForIdle()

        // 3. Switch to 3D View tab and verify OpenGL 3D viewport, cutaway, glass walls, routes, labels & HUD
        composeRule.onNodeWithTag("nav_tab_3d").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("house_3d_viewport").assertIsDisplayed()
        composeRule.onNodeWithTag("validation_badge_3d").assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_cutaway_3d").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_transparent_walls").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("toggle_roof").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_walking_routes").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_room_labels").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("add_3d_component_hud").assertIsDisplayed()

        // 4. Switch to Projects tab and verify Save & Export controls
        composeRule.onNodeWithTag("nav_tab_projects").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_project_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("export_png_button").assertIsDisplayed()
    }

    @Test
    fun errorRecoveryScreenDisplaysAndRecoversOnReset() {
        composeRule.waitForIdle()
        val vm = androidx.lifecycle.ViewModelProvider(composeRule.activity)[com.example.ui.viewmodel.HouseDesignerViewModel::class.java]
        composeRule.runOnUiThread {
            vm.reportFatalError("Simulated startup failure")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_error_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("error_reset_default_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plot_preview_canvas").assertIsDisplayed()
    }

    @Test
    fun pngSnapshotExporterProducesValidPngFile() {
        val plot = PlotSpec()
        val solved = PlotGeometrySolver.solve(plot)
        val project = HouseProject(
            name = "Smoke Test Villa",
            plot = plot,
            floors = listOf(SmartLayoutGenerator.generateDefaultFloor(0, plot, solved))
        )
        val bitmap = android.graphics.Bitmap.createBitmap(320, 480, android.graphics.Bitmap.Config.ARGB_8888)
        val result = com.example.export.PngSnapshotExporter.saveAndPreparePng(
            context = composeRule.activity,
            rawBitmap = bitmap,
            project = project,
            solvedPlot = solved
        )
        bitmap.recycle()
        assertTrue("PNG export should succeed: ${result.error}", result.success)
        assertTrue("Exported PNG file should exist", result.file?.exists() == true)
    }
}
