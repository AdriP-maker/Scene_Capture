package io.scenecapture.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SceneCaptureUiSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun meterTabLabel(): String {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val id = if (ctx.resources.configuration.fontScale >= 1.35f) {
            R.string.nav_meter_short
        } else {
            R.string.nav_meter
        }
        return ctx.getString(id)
    }

    @Test
    fun visorAndAllFourTabsRenderDefaultR100Kit() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Canon EOS R100", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Canon EOS R100", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.visor_controls_toggle), substring = true).assertIsDisplayed()

        // Óptica
        composeRule.onNodeWithText(str(R.string.nav_optics)).performClick()
        composeRule.onNodeWithText(str(R.string.optics_coc_zeiss)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.optics_title)).assertIsDisplayed()

        // Exposímetro
        composeRule.onNodeWithText(meterTabLabel()).performClick()
        composeRule.onNodeWithText(str(R.string.meter_title)).assertIsDisplayed()
        composeRule.onNodeWithText("Av").performScrollTo().performClick()
        composeRule.onNodeWithText("Tv").performScrollTo().performClick()

        // Equipo → Hardware
        composeRule.onNodeWithText(str(R.string.nav_gear)).performClick()
        composeRule.onNodeWithText(str(R.string.gear_tab_hardware)).performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.gear_thermal_title), substring = true).assertIsDisplayed()
    }

    @Test
    fun customLensCrudCreatesAndDeletesLocalLens() {
        val deleteLabel = str(R.string.action_delete)
        composeRule.onNodeWithText(str(R.string.nav_gear)).performClick()
        composeRule.onNodeWithText(str(R.string.gear_tab_lenses)).performScrollTo().performClick()

        composeRule.onNodeWithText("+ ${str(R.string.gear_new_lens)}").performScrollTo().performClick()
        composeRule.onNodeWithText(str(R.string.action_save)).performClick()

        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText("Helios 44-2", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Helios 44-2", substring = true).performScrollTo().assertIsDisplayed()

        // Elimina el lente local recién creado
        val beforeCount = composeRule.onAllNodesWithText(deleteLabel).fetchSemanticsNodes().size
        composeRule.onAllNodesWithText(deleteLabel).onFirst().performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 8_000) {
            composeRule.onAllNodesWithText(deleteLabel).fetchSemanticsNodes().size < beforeCount ||
                composeRule.onAllNodesWithText("Helios 44-2", substring = true)
                    .fetchSemanticsNodes().isEmpty()
        }
    }
}
