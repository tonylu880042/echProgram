package com.echelon.console.presentation

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.echelon.console.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land")
class ConsoleChromeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `header centres title and program name between back button and clock`() {
        var backs = 0
        composeTestRule.activity.setContent {
            ConsoleScaffold(title = "MAKE IT YOURS", subtitle = "FAT BURN", onBack = { backs++ }) {
                Text("BODY")
            }
        }

        val root = composeTestRule.onRoot().getUnclippedBoundsInRoot()
        val subtitle = composeTestRule.onNodeWithText("FAT BURN").getUnclippedBoundsInRoot()
        val subtitleCentre = (subtitle.left + subtitle.right) / 2
        assertTrue(abs((subtitleCentre - (root.left + root.right) / 2).value) < 1f)
        composeTestRule.onNodeWithText("MAKE IT YOURS").assertIsDisplayed()
        composeTestRule.onNodeWithTag(CONSOLE_CLOCK_TAG).assertIsDisplayed()
        composeTestRule.onNodeWithText("BODY").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").assertHeightIsAtLeast(44.dp).performClick()
        assertEquals(1, backs)
    }

    @Test
    fun `header omits back button when there is nowhere to return to`() {
        composeTestRule.activity.setContent {
            ConsoleScaffold(title = "WORKOUT COMPLETE") { Text("BODY") }
        }

        composeTestRule.onNodeWithText("WORKOUT COMPLETE").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Back").assertDoesNotExist()
    }

    @Test
    fun `scaffold without title or back draws no header`() {
        composeTestRule.activity.setContent {
            ConsoleScaffold { Text("BODY") }
        }

        composeTestRule.onNodeWithTag(CONSOLE_CLOCK_TAG).assertDoesNotExist()
    }

    @Test
    fun `choice buttons expose which option is selected`() {
        composeTestRule.activity.setContent {
            Column {
                ConsoleChoiceButton("20 MIN", selected = false, description = "Set 20", onClick = {})
                ConsoleChoiceButton("30 MIN", selected = true, description = "Set 30", onClick = {})
            }
        }

        composeTestRule.onNodeWithContentDescription("Set 20").assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription("Set 30").assertIsSelected().assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun `console button is labelled and clickable in every style`() {
        val clicked = mutableListOf<String>()
        composeTestRule.activity.setContent {
            Column {
                ConsoleButtonStyle.entries.forEach { style ->
                    ConsoleButton(style.name, onClick = { clicked += style.name }, style = style)
                }
            }
        }

        ConsoleButtonStyle.entries.forEach {
            composeTestRule.onNodeWithContentDescription(it.name).assertHeightIsAtLeast(48.dp).performClick()
        }
        assertEquals(ConsoleButtonStyle.entries.map { it.name }, clicked)
    }

    @Test
    fun `large icon button keeps one accessible label and the design height`() {
        composeTestRule.activity.setContent {
            ConsoleButton("Start Workout", onClick = {}, icon = ConsoleIcon.PLAY, size = ConsoleButtonSize.LARGE)
        }

        composeTestRule.onNodeWithContentDescription("Start Workout").assertHeightIsAtLeast(76.dp)
    }

    @Test
    fun `text stays readable on every console surface`() {
        val pairs = mapOf(
            "primary button" to (Sky to ActionFill),
            "selected option" to (Sky to SelectedFill),
            "secondary button" to (PrimaryText to CarbonHigh),
            "danger button" to (Red to RedFill),
            "notice" to (Amber to AmberWell),
            "notice detail" to (NoticeText to AmberWell),
            "muted card label" to (MutedText to CarbonLow),
            "muted control label" to (MutedText to CarbonHigh),
        )
        pairs.forEach { (name, colors) ->
            val ratio = contrast(colors.first, colors.second)
            assertTrue("$name contrast is $ratio", ratio >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `console capitals become title case for buttons and segment tiles`() {
        assertEquals("Fat Burn", "FAT BURN".toTitleCase())
        assertEquals("Run 1 of 3", "RUN 1 OF 3".toTitleCase())
        assertEquals("HIIT 20", "HIIT 20".toTitleCase())
        assertEquals("5K Ready", "5K READY".toTitleCase())
        assertEquals("Cool Down", "Cool Down".toTitleCase())
    }
}
