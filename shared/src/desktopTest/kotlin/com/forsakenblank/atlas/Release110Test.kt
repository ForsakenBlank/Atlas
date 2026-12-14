package com.forsakenblank.atlas

import com.forsakenblank.atlas.data.AppSettings
import com.forsakenblank.atlas.data.Item
import com.forsakenblank.atlas.data.ItemType
import com.forsakenblank.atlas.data.MoneyBill
import com.forsakenblank.atlas.data.Tracker
import com.forsakenblank.atlas.data.TrackerKind
import com.forsakenblank.atlas.data.TrackerWithItem
import com.forsakenblank.atlas.ui.track.GoalPeriod
import com.forsakenblank.atlas.ui.track.TrackerSummary
import com.forsakenblank.atlas.ui.track.parseClockTime
import com.forsakenblank.atlas.ui.track.parseReminderTimes
import com.forsakenblank.atlas.util.MdBlock
import com.forsakenblank.atlas.util.attachmentNames
import com.forsakenblank.atlas.util.linksTo
import com.forsakenblank.atlas.util.noteLinks
import com.forsakenblank.atlas.util.parseMarkdown
import com.forsakenblank.atlas.util.planReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class Release110Test {

    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.of(2026, 10, 7) // a wednesday
    private val now = today.atTime(7, 0).atZone(zone).toInstant().toEpochMilli()

    private fun tracker(id: Long, name: String, kind: TrackerKind = TrackerKind.COUNTER, goal: Int? = null, period: String? = null, reminders: String? = null) =
        TrackerWithItem(Item(id = id, type = ItemType.TRACKER, name = name), Tracker(itemId = id, kind = kind, dailyGoal = goal, goalPeriod = period, reminders = reminders))

    @Test
    fun clockTimesAndReminderLists() {
        assertEquals(20 * 60 + 30, parseClockTime("20:30"))
        assertEquals(8 * 60 + 5, parseClockTime("805"))
        assertEquals(7 * 60, parseClockTime("7"))
        assertNull(parseClockTime("25:00"))
        assertEquals(listOf(480, 1230), parseReminderTimes("1230, 480,junk,480"))
    }

    @Test
    fun weeksStartOnMondayAndMonthsOnTheFirst() {
        assertEquals(LocalDate.of(2026, 10, 5), GoalPeriod.WEEK.start(today))
        assertEquals(LocalDate.of(2026, 10, 1), GoalPeriod.MONTH.start(today))
        assertEquals(today, GoalPeriod.DAY.start(today))
    }

    @Test
    fun weeklyGoalsCountTheWholeWeek() {
        val t = tracker(1, "Gym", TrackerKind.YES_NO, goal = 3, period = "WEEK")
        val summary = TrackerSummary(t.item, t.tracker, todayCount = 1, todaySeconds = 0, periodCount = 2)
        assertEquals(2 / 3f, summary.progress!!, 0.001f)
        assertFalse(summary.goalMet)
        assertEquals("2 of 3 days this week", summary.todayLabel())
    }

    @Test
    fun trackerAndBillRemindersArePlanned() {
        val trackers = listOf(tracker(4, "Water", reminders = "600,1260"))
        val bill = MoneyBill(id = 9, name = "Phone", amountPence = 1500, nextDay = today.plusDays(2).toEpochDay())
        val planned = planReminders(now, zone, AppSettings(), emptyList(), emptyList(), emptyList(), trackers, listOf(bill))
        val water = planned.filter { it.trackerId == 4L }
        assertTrue(water.any { it.key == "tracker-4-$today-600" })
        assertTrue(water.any { it.key == "tracker-4-$today-1260" })
        assertTrue(planned.any { it.key == "bill-9-${today.plusDays(2)}" && it.text == "£15.00 due today" })
        val off = planReminders(now, zone, AppSettings(trackerReminders = false), emptyList(), emptyList(), emptyList(), trackers)
        assertTrue(off.none { it.trackerId != null })
    }

    @Test
    fun noteLinksAndPictures() {
        val text = "See [[Shopping]] and [[ shopping ]] then [[Recipes]].\n![cake](attachment:abc123)"
        assertEquals(listOf("Shopping", "Recipes"), noteLinks(text))
        assertTrue(linksTo(text, "recipes"))
        assertFalse(linksTo(text, "Gym"))
        assertEquals(listOf("abc123"), attachmentNames(text))
        assertTrue(parseMarkdown("![cake](attachment:abc123)").single() is MdBlock.Image)
    }
}
