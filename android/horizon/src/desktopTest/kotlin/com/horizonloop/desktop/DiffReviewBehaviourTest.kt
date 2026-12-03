package com.horizonloop.desktop

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Diff review (numbering, split pairing, decisions, bulk decisions, layout switch) and the code block's header actions. */
@OptIn(ExperimentalTestApi::class)
class DiffReviewBehaviourTest {
    private fun ComposeUiTest.show(content: @Composable () -> Unit) =
        setContent { HzTheme(dark = false, reducedMotion = true) { content() } }

    private fun line(text: String, diff: HzDiff? = null) = HzCodeLine(listOf(HzCodeToken(text)), diff = diff)

    private val files = listOf(
        HzDiffFile(
            "src/Main.kt",
            listOf(
                HzDiffHunk("h1", "@@ -10,3 +10,3 @@ fun main", listOf(line("a"), line("b", HzDiff.Remove), line("c", HzDiff.Add), line("d"))),
                HzDiffHunk("h2", "@@ -40 +40 @@", listOf(line("x", HzDiff.Remove), line("y", HzDiff.Remove), line("z", HzDiff.Add))),
            ),
        ),
    )

    @Test fun numbersFromTheHeaderAndPairsRunsForSplit() {
        val rows = hzNumbered(files[0].hunks[0])
        assertEquals(listOf(10, 11, null, 12), rows.map { it.oldNo })
        assertEquals(listOf(10, null, 11, 12), rows.map { it.newNo })
        val split = hzSplitRows(hzNumbered(files[0].hunks[1]))
        assertEquals(listOf("x" to "z", "y" to null), split.map { it.before?.line?.tokens?.single()?.text to it.after?.line?.tokens?.single()?.text })
        assertEquals(2 to 3, files[0].added to files[0].removed)
    }

    @Test fun aDecisionCollapsesTheHunkAndAcceptAllDecidesThePendingOnes() = runComposeUiTest {
        val decided = mutableListOf<Triple<Int, String, HzDiffDecision>>()
        show { HzDiffReview(files, Modifier.width(700.dp), onHunkDecision = { f, h, d -> decided += Triple(f, h, d) }) }
        onNodeWithText("1 file changed").assertExists()
        onNodeWithText("@@ -10,3 +10,3 @@ fun main").assertExists()
        onAllNodesWithText("Reject").onFirst().performClick()
        waitForIdle()
        assertEquals(listOf(Triple(0, "h1", HzDiffDecision.Rejected)), decided)
        onNodeWithText("Rejected").assertExists()
        onNodeWithText("Accept all").assertIsEnabled().performClick()
        waitForIdle()
        assertEquals(Triple(0, "h2", HzDiffDecision.Accepted), decided.last())
        assertEquals(2, decided.size)
        onNodeWithText("Accepted").assertExists()
        onNodeWithText("Accept all").assertIsNotEnabled()
        onNodeWithText("Reject all").assertIsNotEnabled()
    }

    @Test fun aHostOwnsBulkDecisionsAndControlledStatusesWin() = runComposeUiTest {
        var all = 0
        var each = 0
        val controlled = listOf(files[0].copy(hunks = listOf(files[0].hunks[0].copy(status = HzDiffHunkStatus.Accepted), files[0].hunks[1])))
        show { HzDiffReview(controlled, Modifier.width(700.dp), onHunkDecision = { _, _, _ -> each++ }, onAcceptAll = { all++ }) }
        onNodeWithText("Accepted").assertExists()
        onNodeWithText("Accept all").performClick()
        waitForIdle()
        assertEquals(1 to 0, all to each)
    }

    @Test fun splitDropsTheSignColumn() = runComposeUiTest {
        show { HzDiffReview(files, Modifier.width(700.dp)) }
        onAllNodesWithText("+").assertCountEquals(2)
        onNodeWithText("Split").performClick()
        waitForIdle()
        onAllNodesWithText("+").assertCountEquals(0)
    }

    @Test fun codeBlockNumbersLinesAndOffersInsertAndApply() = runComposeUiTest {
        var inserted = 0
        var applied = 0
        show {
            HzCodeBlock(
                "val a = 1\nval b = 2", Modifier.width(400.dp), language = HzCodeLanguage.Kotlin, showLineNumbers = true,
                onInsert = { inserted++ }, onApply = { applied++ },
            )
        }
        onNodeWithText("1").assertExists()
        onNodeWithText("2").assertExists()
        onNodeWithText("Insert").performClick()
        onNodeWithText("Apply").performClick()
        waitForIdle()
        assertEquals(1 to 1, inserted to applied)
    }

    @Test fun anAppliedCodeBlockShowsTheBadgeInsteadOfApply() = runComposeUiTest {
        show { HzCodeBlock("val a = 1", Modifier.width(400.dp), applied = true, onApply = {}) }
        onNodeWithText("Applied").assertExists()
        assertTrue(onAllNodesWithText("Apply").fetchSemanticsNodes().isEmpty())
    }
}
