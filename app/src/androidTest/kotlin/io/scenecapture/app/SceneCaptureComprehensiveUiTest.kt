package io.scenecapture.app

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.View
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsToggleable
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SceneCaptureComprehensiveUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int): String = composeRule.activity.getString(id)

    private fun meterTabLabel(): String {
        val id = if (composeRule.activity.resources.configuration.fontScale >= 1.35f) {
            R.string.nav_meter_short
        } else {
            R.string.nav_meter
        }
        return composeRule.activity.getString(id)
    }

    private fun gearTabLabel(): String {
        val id = if (composeRule.activity.resources.configuration.fontScale >= 1.35f) {
            R.string.nav_gear_short
        } else {
            R.string.nav_gear
        }
        return composeRule.activity.getString(id)
    }

    private fun ensureReadyAndDismissOnboarding() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("visor_kit_switcher").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("onboard_skip_btn").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isEmpty()
            }
        }
    }

    @Test
    fun welcomeGuideOpensStepsThroughAndDismisses() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithTag("visor_help_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(str(R.string.onboard_step1_title)).assertIsDisplayed()
        composeRule.onNodeWithTag("onboard_next_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(str(R.string.onboard_step2_title)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboard_next_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(str(R.string.onboard_step3_title)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboard_next_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun visorControlsDrawerOrientationGuidesAndMasks() {
        ensureReadyAndDismissOnboarding()

        composeRule.onNodeWithTag("visor_controls_header").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText(str(R.string.frame_orient_portrait))
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithText(str(R.string.frame_orient_portrait)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.frame_orient_auto)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.frame_orient_landscape)).performScrollTo().performClick()

        composeRule.onNodeWithText(str(R.string.guide_golden)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.guide_thirds)).performScrollTo().performClick()

        composeRule.onNodeWithText("2.39:1").performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.aspect_native)).performScrollTo().performClick()

        composeRule.onNodeWithText(str(R.string.visor_safe_zones)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.visor_safe_zones)).performScrollTo().performClick()

        composeRule.onNodeWithTag("visor_controls_header").performScrollTo().performClick()
        composeRule.onNodeWithText("Canon EOS R100", substring = true).assertIsDisplayed()
    }

    @Test
    fun opticsVariableApertureZoomAndDiffractionWarning() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithTag("visor_optics_details_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("optics_focal_slider")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // 18 mm -> 45 mm en RF-S 18-45mm F4.5-6.3 ajusta la apertura mínima disponible a f/6.3
        composeRule.onNodeWithTag("optics_focal_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(45f) }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("f/6.3 (", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("f/6.3 (", substring = true)
            .onFirst()
            .performScrollTo()
            .assertIsDisplayed()

        // Cerrar a f/32 dispara el aviso de difracción (disco de Airy > CoC)
        composeRule.onNodeWithTag("optics_aperture_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(32f) }
        val diffPrefix = composeRule.activity.getString(R.string.optics_diffraction_warn, 0f, 0f)
            .substringBefore("(")
            .trim()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(diffPrefix, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(
            composeRule.onAllNodesWithText(diffPrefix, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )

        // Restaura valores base y cierra la hoja
        composeRule.onNodeWithTag("optics_focal_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(18f) }
        composeRule.onNodeWithTag("optics_aperture_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(4.5f) }
        Espresso.pressBack()
        composeRule.waitForIdle()
    }

    @Test
    fun exposureMeterPermissionHonestyAndManualSolverModes() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithText(meterTabLabel()).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("EV100:", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        val hasCamPerm = ContextCompat.checkSelfPermission(
            composeRule.activity,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasCamPerm) {
            composeRule.onNodeWithText(str(R.string.meter_sensor_paused_no_perm))
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithText(str(R.string.action_grant_camera))
                .performScrollTo()
                .assertIsDisplayed()
        }

        // Acordeón Pro: verifica modo Directo y lo vuelve a plegar
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_pro_accordion"))
        composeRule.onNodeWithTag("meter_pro_accordion").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("meter_mode_direct").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_mode_direct"))
        composeRule.onNodeWithTag("meter_mode_direct").performClick()
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_pro_accordion"))
        composeRule.onNodeWithTag("meter_pro_accordion").performClick()

        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_ev_comp_slider"))
        composeRule.onNodeWithTag("meter_ev_comp_slider")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }

        val manualSourceLabel = str(R.string.meter_manual_source)
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasText(manualSourceLabel))
        composeRule.onNodeWithText(manualSourceLabel).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("meter_manual_ev_slider")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_manual_ev_slider"))
        composeRule.onNodeWithTag("meter_manual_ev_slider")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(15f) }
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasText("EV100: 15.00"))
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("EV100: 15.00")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("EV100: 15.00").assertIsDisplayed()

        // F01: switch de medición puntual fusionado como toggleable accesible
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_spot_switch"))
        composeRule.onNodeWithTag("meter_spot_switch")
            .assertIsToggleable()
            .performClick()
        composeRule.onNodeWithTag("meter_spot_switch").performClick()

        composeRule.onNodeWithTag("meter_lazy_list").performScrollToNode(hasText("Av"))
        composeRule.onNodeWithText("Av").performClick()
        composeRule.onNodeWithText("Tv").performClick()
        composeRule.onNodeWithText("P").performClick()
    }

    @Test
    fun gearCameraOverrideAdapterAndKitActivationCrud() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithTag("gear_section_catalog").performScrollTo().performClick()

        // Camera Override via circular '+' header button + sheet
        composeRule.onNodeWithText(str(R.string.gear_tab_cameras)).performScrollTo().performClick()
        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        val camDeleteTag = "entity_delete_user.cam-eos-r100-personal"
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText("EOS R100 (personal)", substring = true))
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag(camDeleteTag))
        composeRule.onNodeWithTag(camDeleteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag(camDeleteTag).fetchSemanticsNodes().isEmpty()
        }

        // Custom Adapter
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText(str(R.string.gear_tab_adapters)))
        composeRule.onNodeWithText(str(R.string.gear_tab_adapters)).performClick()
        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        val adapterDeleteTag = "entity_delete_user.generic-speed-booster-0-71x"
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText("Generic Speed Booster 0.71x", substring = true))
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag(adapterDeleteTag))
        composeRule.onNodeWithTag(adapterDeleteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag(adapterDeleteTag).fetchSemanticsNodes().isEmpty()
        }

        // Custom Kit & Activation -> jumps to Visor
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag("gear_section_kits"))
        composeRule.onNodeWithTag("gear_section_kits").performClick()
        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        val kitId = "user.kit-kit-producci-n"
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText("Kit Producción", substring = true))
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag("kit_menu_$kitId"))
        composeRule.onNodeWithTag("kit_menu_$kitId").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(str(R.string.action_activate)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(str(R.string.action_activate)).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("visor_kit_switcher")
                .fetchSemanticsNodes().isNotEmpty()
        }

        // Cleanup kit via overflow menu + confirmation dialog
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag("gear_section_kits"))
        composeRule.onNodeWithTag("gear_section_kits").performClick()
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag("kit_menu_$kitId"))
        composeRule.onNodeWithTag("kit_menu_$kitId").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("kit_delete_$kitId").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("kit_delete_$kitId").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("kit_menu_$kitId").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun portraitAndLandscapeRotationPreservesVisorHud() {
        ensureReadyAndDismissOnboarding()
        try {
            composeRule.runOnUiThread {
                composeRule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("Canon EOS R100", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Canon EOS R100", substring = true).assertIsDisplayed()
            composeRule.onNodeWithTag("visor_capsule_aperture").performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("visor_aperture_slider")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("visor_capsule_aperture").performScrollTo().performClick()
        } finally {
            composeRule.runOnUiThread {
                composeRule.activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            composeRule.waitForIdle()
        }
    }

    @Test
    fun olsCalibrationWizardCreatesAppliesAndDeletesProfile() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithText(meterTabLabel()).performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("meter_lazy_list")
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_pro_accordion"))
        composeRule.onNodeWithTag("meter_pro_accordion").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("meter_open_ols_wizard")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("meter_open_ols_wizard"))
        composeRule.onNodeWithTag("meter_open_ols_wizard").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        val deleteLabel = str(R.string.action_delete)
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasText("user.cal-", substring = true))
        composeRule.onAllNodesWithText("user.cal-", substring = true).onFirst().assertIsDisplayed()

        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasText(deleteLabel))
        composeRule.onAllNodesWithText(deleteLabel).onFirst().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText(deleteLabel).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun solarGoldenHourCalculatorSwitchesPresetsAndOffsetsOffline() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithText(meterTabLabel()).performClick()
        composeRule.onNodeWithTag("meter_subtab_sun").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText(str(R.string.sun_current_title))
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(str(R.string.sun_schedule_title), substring = true)
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("Madrid").performScrollTo().performClick()
        composeRule.onNodeWithText("+7d").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Madrid ·", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(str(R.string.sun_noon)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun visorFocalDialEdgeSwipeDoesNotExitAndUpdatesAperture() {
        ensureReadyAndDismissOnboarding()

        composeRule.onNodeWithTag("visor_capsule_focal").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag("visor_focal_slider")
                .fetchSemanticsNodes().isNotEmpty()
        }

        val sliderNode = composeRule.onNodeWithTag("visor_focal_slider").performScrollTo()
        val bounds = sliderNode.fetchSemanticsNode().boundsInRoot
        val decorWidth = composeRule.activity.window.decorView.width
        val minEdgePx = with(composeRule.density) { 18.dp.toPx() }
        assertTrue("Left edge clearance ${bounds.left} < $minEdgePx", bounds.left >= minEdgePx)
        assertTrue(
            "Right edge clearance ${decorWidth - bounds.right} < $minEdgePx",
            (decorWidth - bounds.right) >= minEdgePx,
        )

        val isRtl = composeRule.activity.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        sliderNode.performTouchInput {
            if (isRtl) {
                swipeLeft(startX = right - width * 0.08f, endX = left + width * 0.05f, durationMillis = 350)
            } else {
                swipeRight(startX = left + width * 0.08f, endX = right - width * 0.05f, durationMillis = 350)
            }
        }

        assertFalse("Activity should not exit on dial edge swipe", composeRule.activity.isFinishing)
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Focal: 18", substring = true)
                .fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithText("Canon EOS R100", substring = true).assertIsDisplayed()

        // Restaura el valor base y colapsa el dial
        composeRule.onNodeWithTag("visor_focal_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(18f) }
        composeRule.onNodeWithTag("visor_capsule_focal").performScrollTo().performClick()
    }

    @Test
    fun visorGpuOverlayModesAndSceneAssistToggle() {
        ensureReadyAndDismissOnboarding()

        try {
            composeRule.onNodeWithTag("visor_controls_header").performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("visor_shader_peaking")
                    .fetchSemanticsNodes().isNotEmpty()
            }

            composeRule.onNodeWithTag("visor_shader_peaking").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("visor_shader_zebras").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("visor_shader_false_color").performScrollTo().performClick()

            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("visor_ire_legend")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("visor_ire_legend").assertIsDisplayed()

            composeRule.waitForIdle()
            composeRule.onNodeWithTag("visor_shader_bokeh").performScrollTo().performClick()
            val pausedLabel = str(R.string.visor_thermal_bokeh_paused)
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("visor_bokeh_pill").fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText(pausedLabel).fetchSemanticsNodes().isNotEmpty()
            }
            if (composeRule.onAllNodesWithTag("visor_bokeh_pill").fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag("visor_bokeh_pill").assertIsDisplayed()
            } else {
                composeRule.onNodeWithText(pausedLabel).assertIsDisplayed()
            }

            composeRule.waitForIdle()
            val cardAlreadyVisible = composeRule.onAllNodesWithTag("visor_scene_assist_card")
                .fetchSemanticsNodes().isNotEmpty()
            if (!cardAlreadyVisible) {
                composeRule.onNodeWithTag("visor_scene_assist_toggle")
                    .performScrollTo()
                    .assertIsToggleable()
                    .performClick()
                composeRule.waitUntil(timeoutMillis = 8_000) {
                    composeRule.onAllNodesWithTag("visor_scene_assist_card")
                        .fetchSemanticsNodes().isNotEmpty()
                }
            }
            composeRule.onNodeWithTag("visor_scene_assist_card").assertIsDisplayed()
        } finally {
            if (composeRule.onAllNodesWithTag("visor_shader_off").fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("visor_controls_header").fetchSemanticsNodes().isNotEmpty()
            ) {
                composeRule.onNodeWithTag("visor_controls_header").performScrollTo().performClick()
                composeRule.waitForIdle()
            }
            if (composeRule.onAllNodesWithTag("visor_scene_assist_card").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("visor_scene_assist_toggle").fetchSemanticsNodes().isNotEmpty()
            ) {
                composeRule.onNodeWithTag("visor_scene_assist_toggle").performScrollTo().performClick()
            }
            if (composeRule.onAllNodesWithTag("visor_shader_off").fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag("visor_shader_off").performScrollTo().performClick()
            }
            if (composeRule.onAllNodesWithTag("visor_shader_off").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("visor_controls_header").fetchSemanticsNodes().isNotEmpty()
            ) {
                composeRule.onNodeWithTag("visor_controls_header").performScrollTo().performClick()
            }
        }
    }

    @Test
    fun onboardingScrimBlocksBackgroundTabTaps() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithTag("visor_help_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isNotEmpty()
        }
        // Tocar la zona inferior del scrim (donde está la barra de pestañas detrás)
        composeRule.onNodeWithTag("welcome_onboarding_overlay").performTouchInput {
            val tapX = center.x
            val tapY = bottom - height * 0.04f
            down(androidx.compose.ui.geometry.Offset(tapX, tapY))
            up()
        }
        composeRule.waitForIdle()
        // El overlay debe seguir visible y al cerrarlo debemos permanecer en Visor
        composeRule.onNodeWithTag("welcome_onboarding_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("onboard_skip_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("welcome_onboarding_overlay").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("visor_kit_switcher").assertIsDisplayed()
    }

    @Test
    fun misuseFormsRejectInvalidOpticalValuesWithoutCrashing() {
        ensureReadyAndDismissOnboarding()

        // 1. CoC override inválido ("0" y "NaN") deshabilita Guardar
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithTag("gear_section_catalog").performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.gear_tab_cameras)).performScrollTo().performClick()
        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("cam_coc_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("cam_coc_input").performTextClearance()
        composeRule.onNodeWithTag("cam_coc_input").performTextInput("0")
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("cam_coc_input").performTextClearance()
        composeRule.onNodeWithTag("cam_coc_input").performTextInput("NaN")
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText(str(R.string.action_cancel)).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn").fetchSemanticsNodes().isEmpty()
        }

        // 2. Lente con focalMin > focalMax, maxF = 32, MFD = 25 deshabilita Guardar
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText(str(R.string.gear_tab_lenses)))
        composeRule.onNodeWithText(str(R.string.gear_tab_lenses)).performClick()
        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("lens_fmin_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("lens_fmin_input").performTextClearance()
        composeRule.onNodeWithTag("lens_fmin_input").performTextInput("85")
        composeRule.onNodeWithTag("lens_fmax_input").performTextClearance()
        composeRule.onNodeWithTag("lens_fmax_input").performTextInput("24")
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("lens_fmin_input").performTextClearance()
        composeRule.onNodeWithTag("lens_fmin_input").performTextInput("24")
        composeRule.onNodeWithTag("lens_maxf_input").performTextClearance()
        composeRule.onNodeWithTag("lens_maxf_input").performTextInput("32")
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("lens_maxf_input").performTextClearance()
        composeRule.onNodeWithTag("lens_maxf_input").performTextInput("2.8")
        composeRule.onNodeWithTag("lens_mfd_input").performTextClearance()
        composeRule.onNodeWithTag("lens_mfd_input").performTextInput("25")
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText(str(R.string.action_cancel)).performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn").fetchSemanticsNodes().isEmpty()
        }

        // 3. Coordenadas solares "NaN" muestran error inline sin crashear
        composeRule.onNodeWithText(meterTabLabel()).performClick()
        composeRule.onNodeWithTag("meter_subtab_sun").performScrollTo().performClick()
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("sun_coords_toggle"))
        composeRule.onNodeWithTag("sun_coords_toggle").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("sun_lat_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sun_lat_input").performTextClearance()
        composeRule.onNodeWithTag("sun_lat_input").performTextInput("NaN")
        composeRule.onNodeWithTag("sun_coords_save_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("sun_coords_error").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("meter_lazy_list")
            .performScrollToNode(hasTestTag("sun_coords_error"))
        composeRule.onNodeWithTag("sun_coords_error").assertIsDisplayed()
    }

    @Test
    fun nonAsciiKitNameCreatesDistinctEntryAndRequiresDeleteConfirmation() {
        ensureReadyAndDismissOnboarding()
        val nonAsciiName = "كاميرا"
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("kit_name_input").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("kit_name_input").performTextClearance()
        composeRule.onNodeWithTag("kit_name_input").performTextInput(nonAsciiName)
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText(nonAsciiName))
        composeRule.onNodeWithText(nonAsciiName).assertIsDisplayed()

        // Limpia mediante el diálogo de confirmación
        val menuNodes = composeRule.onAllNodes(
            androidx.compose.ui.test.SemanticsMatcher("kit_menu_prefix") { node ->
                node.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)
                    ?.startsWith("kit_menu_") == true
            },
        ).fetchSemanticsNodes()
        val createdMenuTag = menuNodes
            .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag] }
            .first { it != "kit_menu_user.kit-eos-r100" }
        val deleteTag = createdMenuTag.replace("kit_menu_", "kit_delete_")
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag(createdMenuTag))
        composeRule.onNodeWithTag(createdMenuTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag(deleteTag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag(deleteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        // Cancelar no borra el kit
        composeRule.onNodeWithText(str(R.string.action_cancel)).performClick()
        composeRule.onNodeWithText(nonAsciiName).assertIsDisplayed()

        // Confirmar sí borra el kit
        composeRule.onNodeWithTag(createdMenuTag).performClick()
        composeRule.onNodeWithTag(deleteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText(nonAsciiName).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun themeModeSwitchesBetweenLightDarkAndSystemWithoutCrashing() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithTag("gear_section_phone").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("theme_mode_light").fetchSemanticsNodes().isNotEmpty()
        }
        try {
            composeRule.onNodeWithTag("gear_lazy_list")
                .performScrollToNode(hasTestTag("theme_mode_light"))
            composeRule.onNodeWithTag("theme_mode_light").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithText(meterTabLabel()).performClick()
            composeRule.onNodeWithText("EV100:", substring = true).assertIsDisplayed()
            composeRule.onNodeWithText(str(R.string.nav_visor)).performClick()
            composeRule.onNodeWithTag("visor_kit_switcher").assertIsDisplayed()

            composeRule.onNodeWithText(gearTabLabel()).performClick()
            composeRule.onNodeWithTag("gear_section_phone").performScrollTo().performClick()
            composeRule.onNodeWithTag("gear_lazy_list")
                .performScrollToNode(hasTestTag("theme_mode_dark"))
            composeRule.onNodeWithTag("theme_mode_dark").performClick()
            composeRule.waitForIdle()
        } finally {
            composeRule.onNodeWithTag("gear_lazy_list")
                .performScrollToNode(hasTestTag("theme_mode_system"))
            composeRule.onNodeWithTag("theme_mode_system").performClick()
            composeRule.waitForIdle()
        }
    }
}
