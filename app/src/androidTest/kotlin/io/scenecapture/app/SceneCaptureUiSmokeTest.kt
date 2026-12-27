package io.scenecapture.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SceneCaptureUiSmokeTest {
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
    fun visorThreeSpacesAndOpticsSheetRenderDefaultR100Kit() {
        ensureReadyAndDismissOnboarding()
        composeRule.onNodeWithText("Canon EOS R100", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("visor_controls_header").assertIsDisplayed()

        // Detalles ópticos integrados como hoja deslizable en el Visor
        composeRule.onNodeWithTag("visor_optics_details_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText(str(R.string.optics_title)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(str(R.string.optics_coc_zeiss)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.optics_title)).assertIsDisplayed()
        Espresso.pressBack()
        composeRule.waitForIdle()

        // Luz y Sol
        composeRule.onNodeWithText(meterTabLabel()).performClick()
        composeRule.onNodeWithText("EV100:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Av").performScrollTo().performClick()
        composeRule.onNodeWithText("Tv").performScrollTo().performClick()

        // Mi Equipo → nombres reales y sección Teléfono
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithText("Canon EOS R100 · APS-C", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("gear_section_phone").performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.gear_thermal_title), substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun customLensCrudCreatesAndDeletesLocalLens() {
        ensureReadyAndDismissOnboarding()
        val deleteTag = "entity_delete_user.vintage-helios-44-2-58mm-f-2"
        composeRule.onNodeWithText(gearTabLabel()).performClick()
        composeRule.onNodeWithTag("gear_section_catalog").performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.gear_tab_lenses)).performScrollTo().performClick()

        composeRule.onNodeWithTag("gear_add_fab").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("form_save_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("form_save_btn").performScrollTo().performClick()
        composeRule.waitForIdle()

        // LazyColumn virtualiza filas fuera de pantalla: desplazarse al lente recién creado
        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasText("Helios 44-2", substring = true))
        composeRule.onNodeWithText("Helios 44-2", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("gear_lazy_list")
            .performScrollToNode(hasTestTag(deleteTag))
        composeRule.onNodeWithTag(deleteTag).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("confirm_delete_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("confirm_delete_btn").performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithTag(deleteTag).fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithText("Helios 44-2", substring = true)
                    .fetchSemanticsNodes().isEmpty()
        }
    }
}
