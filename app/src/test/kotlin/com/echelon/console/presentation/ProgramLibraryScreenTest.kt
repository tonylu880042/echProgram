package com.echelon.console.presentation

import android.view.WindowManager
import android.view.inspector.WindowInspector
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.activity.compose.setContent
import com.echelon.console.MainActivity
import com.echelon.console.data.StaticProgramCatalog
import com.echelon.console.domain.ProgramCategory
import com.echelon.console.domain.ProgramId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProgramLibraryScreenTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `ready page exposes heading hero goals in order and all programs`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = {},
            )
        }

        composeTestRule.onNodeWithText("What do you want today?").assertIsDisplayed()
        val expectedHeroOrder = listOf("FAT BURN", "GLUTE BLAST", "VERTICAL", "SURPRISE ME")
        expectedHeroOrder.forEach { title ->
            composeTestRule.onNodeWithText(title).assertIsDisplayed()
        }
        val renderedHeroOrder = composeTestRule
            .onRoot(useUnmergedTree = true)
            .fetchSemanticsNode()
            .flatten()
            .mapNotNull { it.textValue() }
            .filter { it in expectedHeroOrder }
        assertEquals(expectedHeroOrder, renderedHeroOrder)
        composeTestRule.onNodeWithText("All Programs").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `exit button is shown when provided and invokes exit callback`() {
        var exited = false
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = {},
                onExit = { exited = true },
            )
        }

        composeTestRule.onNodeWithContentDescription("Exit app").assertIsDisplayed().performClick()
        assertTrue(exited)
    }

    @Test
    fun `program library displays total count covering featured and supporting programs`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = {},
            )
        }

        composeTestRule.onNodeWithText("22 programs (4 featured + 18 below)").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `clicking a hero emits select and open events`() {
        val actions = mutableListOf<ProgramLibraryAction>()
        val opened = mutableListOf<ProgramId>()
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = actions::add,
                onOpenProgram = opened::add,
            )
        }

        composeTestRule.onNodeWithText("VERTICAL").performClick()

        assertEquals(
            listOf(ProgramLibraryAction.SelectHero(ProgramId("VERTICAL"))),
            actions,
        )
        assertEquals(listOf(ProgramId("VERTICAL")), opened)
    }

    @Test
    fun `clicking a supporting program card opens its program`() {
        val opened = mutableListOf<ProgramId>()
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = {},
                onOpenProgram = opened::add,
            )
        }

        composeTestRule.onNodeWithText("All Programs").performScrollTo()
        composeTestRule.onNodeWithText("SUMMIT").performScrollTo().performClick()

        assertEquals(listOf(ProgramId("SUMMIT")), opened)
    }

    @Test
    fun `filter menu emits category action`() {
        val actions = mutableListOf<ProgramLibraryAction>()
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = actions::add,
            )
        }

        composeTestRule.onNodeWithText("Filter").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription("Filter SWEAT").performScrollTo().performClick()

        assertEquals(
            listOf(ProgramLibraryAction.FilterPrograms(ProgramCategory.SWEAT)),
            actions,
        )
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun `filter menu floats above the cards and marks the active category`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState().copy(activeCategory = ProgramCategory.SWEAT),
                onAction = {},
            )
        }
        val before = composeTestRule.onNodeWithText("SUMMIT").fetchSemanticsNode().boundsInRoot

        composeTestRule.onNodeWithText("Filter").performClick()

        composeTestRule.onNodeWithContentDescription("Filter SWEAT").assertIsSelected()
        composeTestRule.onNodeWithContentDescription("Filter ALL").assertIsNotSelected()
        val buttonBottom = composeTestRule.onNodeWithText("Filter").fetchSemanticsNode().boundsInRoot.bottom
        val menu = WindowInspector.getGlobalWindowViews()
            .single { it !== composeTestRule.activity.window.decorView }
            .layoutParams as WindowManager.LayoutParams
        assertTrue("menu at ${menu.y} covers its button ending at $buttonBottom", menu.y >= buttonBottom)
        assertEquals(before, composeTestRule.onNodeWithText("SUMMIT").fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun `loading state is visible`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = ProgramLibraryUiState.Loading,
                onAction = {},
            )
        }
        composeTestRule.onNodeWithText("LOADING PROGRAM LIBRARY").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun `a filter with no matches offers all programs again`() {
        val actions = mutableListOf<ProgramLibraryAction>()
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState().copy(visiblePrograms = emptyList(), activeCategory = ProgramCategory.SWEAT),
                onAction = actions::add,
            )
        }

        composeTestRule.onNodeWithText("What do you want today?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Filter").assertIsDisplayed()
        composeTestRule.onNodeWithText("No programs match this filter").assertIsDisplayed()
        composeTestRule.onNodeWithText("FAT BURN").assertDoesNotExist()
        composeTestRule.onNodeWithText("Show All Programs").performClick()

        assertEquals(listOf(ProgramLibraryAction.FilterPrograms(ProgramCategory.ALL)), actions)
    }

    @Test
    fun `filter menu leaves out a category whose only program is featured`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(state = readyState(), onAction = {})
        }

        composeTestRule.onNodeWithText("Filter").performScrollTo().performClick()

        composeTestRule.onNodeWithContentDescription("Filter SWEAT").assertExists()
        composeTestRule.onNodeWithContentDescription("Filter SURPRISE").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun `load failure keeps the way out and offers another try`() {
        val actions = mutableListOf<ProgramLibraryAction>()
        var exited = false
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = ProgramLibraryUiState.Error("Catalog offline"),
                onAction = actions::add,
                onExit = { exited = true },
            )
        }

        composeTestRule.onNodeWithText("What do you want today?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Programs couldn't load").assertIsDisplayed()
        composeTestRule.onNodeWithText("Check the connection and try again.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Try Again").performClick()
        composeTestRule.onNodeWithContentDescription("Exit app").performClick()

        assertEquals(listOf(ProgramLibraryAction.Retry), actions)
        assertTrue(exited)
    }

    @Test
    fun `chrome has no placeholder navigation or status that does nothing`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = {},
            )
        }

        listOf("Dashboard", "Programs", "Free Run", "History", "Settings", "TELEMETRY", "BT", "WF", "BAT", "PROFILE")
            .forEach { label -> composeTestRule.onAllNodesWithText(label).assertCountEquals(0) }
        composeTestRule.onAllNodesWithContentDescription("Dashboard").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land")
    fun `landscape content stays inside safe drawing insets`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(
                state = readyState(),
                onAction = {},
            )
        }
        composeTestRule.runOnIdle {
            WindowCompat.setDecorFitsSystemWindows(composeTestRule.activity.window, false)
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 24, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 24))
                .build()
            ViewCompat.dispatchApplyWindowInsets(composeTestRule.activity.window.decorView, insets)
        }
        composeTestRule.waitForIdle()

        val heading = composeTestRule.onNodeWithText("What do you want today?")
            .fetchSemanticsNode()
        val allPrograms = composeTestRule.onNodeWithText("All Programs")
            .performScrollTo()
            .fetchSemanticsNode()
        val root = composeTestRule.onRoot().fetchSemanticsNode()

        assertTrue("heading overlaps status bar", heading.boundsInRoot.top >= 24f)
        assertTrue(
            "all programs overlaps navigation bar",
            allPrograms.boundsInRoot.bottom <= root.boundsInRoot.bottom - 24f,
        )
        composeTestRule.onNodeWithText("All Programs").assertIsDisplayed()
    }

    @Test
    fun `every program card shows its intensity profile`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(state = readyState(), onAction = {})
        }
        val catalog = StaticProgramCatalog()
        val titles = catalog.listHeroPrograms().map { it.title } + catalog.listPrograms().map { it.title }

        titles.forEach { title ->
            composeTestRule
                .onNodeWithContentDescription("$title intensity profile", substring = true, useUnmergedTree = true)
                .assertExists()
        }
        composeTestRule
            .onNodeWithContentDescription(
                "FAT BURN intensity profile, 9 segments, peak effort 5 of 5",
                useUnmergedTree = true,
            )
            .assertExists()
    }

    @Test
    fun `hero card facts come from the catalog instead of fixed copy`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(state = readyState(), onAction = {})
        }

        composeTestRule.onAllNodesWithText("INTENSITY: MEDIUM", useUnmergedTree = true)[0].assertIsDisplayed()
        composeTestRule.onNodeWithText("4.5%", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(
            "GLUTE BLAST and VERTICAL are the high-intensity heroes",
            2,
            composeTestRule.onAllNodesWithText("INTENSITY: HIGH", useUnmergedTree = true).fetchSemanticsNodes().size,
        )
        composeTestRule.onNodeWithText("135–155", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("TARGET HR", useUnmergedTree = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("STRENGTH", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land")
    fun `first landscape screen shows two full rows of supporting programs`() {
        composeTestRule.activity.setContent {
            ProgramLibraryScreen(state = readyState(), onAction = {})
        }
        val root = composeTestRule.onRoot().fetchSemanticsNode().boundsInRoot

        listOf("Open SUMMIT", "Open 5K READY", "Open ZONE 2", "Open WALK + RUN").forEach { description ->
            val node = composeTestRule.onNodeWithContentDescription(description).fetchSemanticsNode()
            val visibleHeight = node.boundsInRoot.height
            assertTrue(
                "$description shows $visibleHeight of ${node.size.height} px above ${root.bottom}",
                visibleHeight > 0f && visibleHeight >= node.size.height - 1f,
            )
        }
    }

    private fun readyState(): ProgramLibraryUiState.Ready {
        val catalog = StaticProgramCatalog()
        return ProgramLibraryUiState.Ready(
            heroPrograms = catalog.listHeroPrograms(),
            visiblePrograms = catalog.listPrograms(),
        )
    }

    private fun SemanticsNode.flatten(): List<SemanticsNode> =
        listOf(this) + children.flatMap { it.flatten() }

    private fun SemanticsNode.textValue(): String? =
        config.getOrElse(SemanticsProperties.Text) { emptyList() }
            .joinToString(separator = "") { it.text }
            .takeIf { it.isNotEmpty() }
}
