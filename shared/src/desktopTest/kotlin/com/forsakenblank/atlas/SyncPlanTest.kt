package com.forsakenblank.atlas

import com.forsakenblank.atlas.sync.Change
import com.forsakenblank.atlas.sync.Direction
import com.forsakenblank.atlas.sync.Kind
import com.forsakenblank.atlas.sync.Scope
import com.forsakenblank.atlas.sync.SyncPlanner
import com.forsakenblank.atlas.sync.SyncRecord
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPlanTest {

    private fun record(kind: String, uid: String, vararg fields: Pair<String, Any?>) = SyncRecord(
        kind,
        uid,
        JsonObject(fields.associate { (k, v) -> k to if (v == null) kotlinx.serialization.json.JsonNull else JsonPrimitive(v.toString()) }),
    )

    private fun tracker(uid: String, name: String = "Reading") = record(Kind.ITEM, uid, "type" to "TRACKER", "name" to name, "parentId" to null)

    private fun log(uid: String, tracker: String, at: Long, seconds: Long) =
        record(Kind.LOG, uid, "trackerId" to tracker, "timestamp" to at, "durationSeconds" to seconds, "value" to 1.0)

    private fun baseOf(vararg records: SyncRecord) = records.associate { it.key to it.hash }

    @Test
    fun timeLoggedOnBothDevicesAddsUp() {
        val reading = tracker("t1")
        val before = log("l0", "t1", 1_000, 600)
        val onPc = log("l1", "t1", 2_000, 600)
        val onPhone = log("l2", "t1", 3_000, 300)
        val point = baseOf(reading, before)

        val plan = SyncPlanner.plan(listOf(reading, before, onPhone), listOf(reading, before, onPc), point, point)
        val result = plan.resolve(emptyMap())

        // the phone gets the pc's 10 minutes and the pc gets the phone's 5, nothing is replaced
        assertEquals(listOf("l1"), result.localUpserts.map { it.uid })
        assertEquals(listOf("l2"), result.remoteUpserts.map { it.uid })
        assertTrue(result.localDeletes.isEmpty() && result.remoteDeletes.isEmpty())
    }

    @Test
    fun deletesOnOneSideReachTheOther() {
        val reading = tracker("t1")
        val gone = log("l1", "t1", 1_000, 60)
        val point = baseOf(reading, gone)
        val plan = SyncPlanner.plan(listOf(reading), listOf(reading, gone), point, point)

        val item = plan.items.single()
        assertEquals(Direction.OUT, item.direction)
        assertEquals(Change.DELETED, item.change)
        assertEquals(listOf("l1"), plan.resolve(emptyMap()).remoteDeletes.map { it.uid })
    }

    @Test
    fun editsOnBothSidesShowBothWaysWithTheNewerOneTicked() {
        val old = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Shopping", "updated" to 1)
        val mine = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Shopping list", "updated" to 5)
        val theirs = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Shop", "updated" to 9)

        val plan = SyncPlanner.plan(listOf(mine), listOf(theirs), baseOf(old), baseOf(old))
        assertEquals(2, plan.items.size)
        val incoming = plan.incoming.single()
        val outgoing = plan.outgoing.single()
        assertTrue(incoming.paired && outgoing.paired)
        assertTrue(incoming.default && !outgoing.default)
        assertEquals(outgoing.key, incoming.pairKey)

        // ticking both still sends only one way
        val result = plan.resolve(mapOf(incoming.key to true, outgoing.key to true))
        assertEquals(listOf("Shop"), result.localUpserts.map { it.text("name") })
        assertTrue(result.remoteUpserts.isEmpty())
    }

    @Test
    fun anUntickedChangeIsSkippedForGood() {
        val old = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Plan")
        val theirs = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Plan B")

        // they changed it last time, it was unticked, and both kept their own as their sync point
        val plan = SyncPlanner.plan(listOf(old), listOf(theirs), baseOf(old), baseOf(theirs))
        assertTrue(plan.items.isEmpty())
    }

    @Test
    fun somethingNewThatWasUntickedIsOfferedAgain() {
        val note = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Ideas")
        val plan = SyncPlanner.plan(emptyList(), listOf(note), emptyMap(), baseOf(note))
        val item = plan.items.single()
        assertEquals(Direction.IN, item.direction)
        assertEquals(Change.NEW, item.change)
    }

    @Test
    fun aDeleteOfSomethingChangedOnTheOtherSideIsUnticked() {
        val old = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Plan")
        val edited = record(Kind.ITEM, "n1", "type" to "NOTE", "name" to "Plan, edited")
        val plan = SyncPlanner.plan(listOf(edited), emptyList(), baseOf(old), baseOf(old))
        val item = plan.items.single()
        assertEquals(Change.DELETED, item.change)
        assertEquals(Direction.IN, item.direction)
        assertTrue(!item.default)
    }

    @Test
    fun theSameStarterTrackerOnBothDevicesBecomesOne() {
        val mine = tracker("mine-uid", "Water")
        val theirs = tracker("their-uid", "Water")
        val theirLog = log("l1", "their-uid", 1_000, 0)

        val plan = SyncPlanner.plan(listOf(mine), listOf(theirs, theirLog), emptyMap(), emptyMap())

        assertEquals("mine-uid", plan.relinks.single().to)
        // the tracker matched, only the log is new, and it now points at this device's tracker
        val item = plan.items.single()
        assertEquals(Kind.LOG, item.kind)
        assertEquals("mine-uid", item.theirs!!.text("trackerId"))
    }

    @Test
    fun aLogIsSkippedWhenItsTrackerIsLeftBehind() {
        val newTracker = tracker("t9", "Guitar")
        val newLog = log("l9", "t9", 1_000, 60)
        val plan = SyncPlanner.plan(emptyList(), listOf(newTracker, newLog), emptyMap(), emptyMap())

        val result = plan.resolve(mapOf("IN:item/t9" to false))
        assertTrue(result.localUpserts.isEmpty())
    }

    @Test
    fun fingerprintsIgnoreFieldOrderAndTimestamps() {
        val a = record(Kind.ITEM, "x", "type" to "NOTE", "name" to "A", "updated" to 1)
        val b = SyncRecord(Kind.ITEM, "x", JsonObject(mapOf("updated" to JsonPrimitive(99), "name" to JsonPrimitive("A"), "type" to JsonPrimitive("NOTE"))))
        assertEquals(a.hash, b.hash)
    }

    @Test
    fun aDeviceThatOnlyKeepsSomeThingsOnlySeesThose() {
        val note = record(Kind.ITEM, "n", "type" to "NOTE", "name" to "Ideas")
        val timer = SyncRecord(
            Kind.ITEM, "t",
            JsonObject(mapOf("type" to JsonPrimitive("TRACKER"), "name" to JsonPrimitive("Coding"), "tracker" to JsonObject(mapOf("kind" to JsonPrimitive("TIMER"))))),
        )
        val counter = SyncRecord(
            Kind.ITEM, "c",
            JsonObject(mapOf("type" to JsonPrimitive("TRACKER"), "name" to JsonPrimitive("Water"), "tracker" to JsonObject(mapOf("kind" to JsonPrimitive("COUNTER"))))),
        )
        val timerLog = log("l1", "t", 1, 60)
        val counterLog = log("l2", "c", 1, 0)
        val task = record(Kind.TASK, "k", "title" to "Bins")

        val scope = Scope.from(Json.parseToJsonElement("""{"kinds":["item","log"],"items":["NOTE","TRACKER:TIMER"]}"""))
        val kept = scope.filter(listOf(note, timer, counter, timerLog, counterLog, task)).map { it.uid }

        assertEquals(listOf("n", "t", "l1"), kept)
        assertEquals(6, Scope.from(null).filter(listOf(note, timer, counter, timerLog, counterLog, task)).size)
    }
}
