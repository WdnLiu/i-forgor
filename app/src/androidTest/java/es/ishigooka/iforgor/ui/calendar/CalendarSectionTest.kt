package es.ishigooka.iforgor.ui.calendar

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ishigooka.iforgor.ui.common.formatDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.YearMonth

/** The month pager must come to rest on the month the header shows. */
@RunWith(AndroidJUnit4::class)
class CalendarSectionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val start = YearMonth.of(2026, 12)
    private var visible by mutableStateOf(start)

    @Test
    fun touchDuringAnArrowAnimationLeavesHeaderAndPagerOnTheSameMonth() {
        show()

        for (animatedFor in listOf(48L, 96L, 160L, 256L)) {
            composeRule.runOnIdle { visible = start }
            composeRule.waitForIdle()

            composeRule.mainClock.autoAdvance = false
            changeMonth(start.plusMonths(1))
            advanceFrames(animatedFor)
            composeRule.onNodeWithTag(CALENDAR_MONTH_BODY_TAG).performTouchInput { down(center) }
            advanceFrames(HOLD_MILLIS)
            composeRule.onNodeWithTag(CALENDAR_MONTH_BODY_TAG).performTouchInput { up() }
            composeRule.mainClock.autoAdvance = true
            composeRule.waitForIdle()

            assertEquals("touched after $animatedFor ms", visible, monthOnScreen())
        }
    }

    @Test
    fun rapidMonthChangesSettleOnTheLastOne() {
        show()

        composeRule.mainClock.autoAdvance = false
        repeat(3) {
            changeMonth(visible.plusMonths(1))
            advanceFrames(80)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertEquals(start.plusMonths(3), visible)
        assertEquals(visible, monthOnScreen())
    }

    @Test
    fun reversingAnArrowAnimationRecentresTheMonth() {
        show()
        val centred = middleOfMonthX(start)

        for (animatedFor in listOf(48L, 96L, 160L, 256L)) {
            composeRule.mainClock.autoAdvance = false
            changeMonth(start.plusMonths(1))
            advanceFrames(animatedFor)
            changeMonth(start)
            composeRule.mainClock.autoAdvance = true
            composeRule.waitForIdle()

            assertEquals("reversed after $animatedFor ms", start, visible)
            assertEquals("reversed after $animatedFor ms", centred, middleOfMonthX(start), 1f)
        }
    }

    private fun middleOfMonthX(month: YearMonth): Float =
        composeRule
            .onNodeWithContentDescription(formatDate(month.atDay(15)), substring = true)
            .fetchSemanticsNode()
            .positionInRoot
            .x

    private fun show() {
        composeRule.setContent {
            CalendarSection(
                grid = calendarGrid(visible, DayOfWeek.MONDAY),
                month = null,
                failed = false,
                selectedDate = start.atDay(1),
                today = start.atDay(1),
                onSelectDate = {},
                onPreviousMonth = { visible = visible.minusMonths(1) },
                onNextMonth = { visible = visible.plusMonths(1) },
                onShowMonth = { visible = it },
                onRetry = {},
            )
        }
    }

    private fun changeMonth(month: YearMonth) {
        composeRule.runOnUiThread {
            visible = month
            Snapshot.sendApplyNotifications()
        }
    }

    /** Advances frame by frame, running the work each frame posts, as a device does. */
    private fun advanceFrames(millis: Long) {
        repeat((millis / FRAME_MILLIS).toInt()) {
            composeRule.waitForIdle()
            composeRule.mainClock.advanceTimeByFrame()
        }
        composeRule.waitForIdle()
    }

    /** The month whose 15th, a date no neighbouring grid repeats, is inside the calendar body. */
    private fun monthOnScreen(): YearMonth? {
        val body = composeRule.onNodeWithTag(CALENDAR_MONTH_BODY_TAG).fetchSemanticsNode().boundsInRoot
        return (-4L..4L).map { start.plusMonths(it) }.firstOrNull { month ->
            composeRule
                .onAllNodesWithContentDescription(formatDate(month.atDay(15)), substring = true)
                .fetchSemanticsNodes()
                .any { it.boundsInRoot.width > 0 && body.contains(it.boundsInRoot.center) }
        }
    }

    private companion object {
        const val FRAME_MILLIS = 16L
        const val HOLD_MILLIS = 300L
    }
}
