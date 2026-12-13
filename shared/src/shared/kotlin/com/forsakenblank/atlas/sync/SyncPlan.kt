package com.forsakenblank.atlas.sync

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// Sync works the way Prism's does. Each device keeps its own sync point for every other device: what all its
// rows looked like right after the two last synced. What changed on a device since then is offered to the other
// one, in both directions, as a list to tick or untick:
//   - something new on one side goes to the other (unticked, it is offered again next time)
//   - something changed on one side replaces the other side's copy (unticked, it is skipped for good)
//   - something deleted on one side is deleted on the other, unless the other side changed it since
//   - changed on both sides: it shows up in both directions, the newer one ticked, ticking one unticks the other
// Tracker logs and money entries are rows of their own, so time and money from both sides simply add up.

// which way a change travels
enum class Direction { IN, OUT }

// what happened on the side the change comes from
enum class Change { NEW, CHANGED, DELETED }

class PlanItem(
    val kind: String,
    val uid: String,
    val mine: SyncRecord?,
    val theirs: SyncRecord?,
    val direction: Direction,
    val change: Change,
    // ticked unless something on the receiving side would be lost
    val default: Boolean,
    // changed on both sides, this item has a partner going the other way and only one of the two can be ticked
    val paired: Boolean = false,
) {
    val recordKey: String get() = "$kind/$uid"
    val key: String get() = "${direction.name}:$kind/$uid"
    val pairKey: String? get() = if (paired) "${(if (direction == Direction.IN) Direction.OUT else Direction.IN).name}:$kind/$uid" else null

    // the version that would be written on the other side
    val sent: SyncRecord? get() = if (direction == Direction.IN) theirs else mine
}

class SyncPlan(
    val items: List<PlanItem>,
    // rows both devices made on their own that turned out to be the same thing
    val relinks: List<Relink>,
    // what each side has after the relinks, used to keep a log from going where its tracker will not be
    private val mineKeys: Set<String>,
    private val theirKeys: Set<String>,
) {
    val incoming: List<PlanItem> get() = items.filter { it.direction == Direction.IN }
    val outgoing: List<PlanItem> get() = items.filter { it.direction == Direction.OUT }

    fun defaults(): Map<String, Boolean> = items.associate { it.key to it.default }

    // ticked: item key to whether it is ticked, anything missing takes its default
    fun resolve(ticked: Map<String, Boolean>): Resolution {
        val on = items.associate { it.key to (ticked[it.key] ?: it.default) }.toMutableMap()
        // a pair can only go one way, if both are ticked the incoming one wins
        for (item in items) {
            val other = item.pairKey ?: continue
            if (item.direction == Direction.OUT && on[item.key] == true && on[other] == true) on[item.key] = false
        }

        // a row whose parent will not be on that side is left out, it would have nowhere to go
        while (true) {
            val here = after(on, Direction.IN, mineKeys)
            val there = after(on, Direction.OUT, theirKeys)
            val orphans = items.filter { item ->
                if (on[item.key] != true) return@filter false
                val row = item.sent ?: return@filter false
                val field = Kind.required[row.kind] ?: return@filter false
                val target = Kind.links.getValue(row.kind).getValue(field)
                val parent = row.text(field) ?: return@filter true
                "$target/$parent" !in (if (item.direction == Direction.IN) here else there)
            }
            if (orphans.isEmpty()) break
            orphans.forEach { on[it.key] = false }
        }

        val localUpserts = mutableListOf<SyncRecord>()
        val localDeletes = mutableListOf<RecordRef>()
        val remoteUpserts = mutableListOf<SyncRecord>()
        val remoteDeletes = mutableListOf<RecordRef>()
        for (item in items) {
            if (on[item.key] != true) continue
            val ref = RecordRef(item.kind, item.uid)
            when (item.direction) {
                Direction.IN -> if (item.change == Change.DELETED) localDeletes += ref else localUpserts += item.theirs!!
                Direction.OUT -> if (item.change == Change.DELETED) remoteDeletes += ref else remoteUpserts += item.mine!!
            }
        }
        return Resolution(localUpserts, localDeletes, remoteUpserts, remoteDeletes, relinks)
    }

    // the keys one side will hold once the ticked changes coming to it are in place
    private fun after(on: Map<String, Boolean>, coming: Direction, start: Set<String>): Set<String> {
        val out = HashSet(start)
        for (item in items) {
            if (item.direction != coming || on[item.key] != true) continue
            if (item.change == Change.DELETED) out -= item.recordKey else out += item.recordKey
        }
        return out
    }
}

class Resolution(
    val localUpserts: List<SyncRecord>,
    val localDeletes: List<RecordRef>,
    val remoteUpserts: List<SyncRecord>,
    val remoteDeletes: List<RecordRef>,
    val relinks: List<Relink>,
)

object SyncPlanner {

    // minePoint and theirPoint: each side's rows (key to fingerprint) right after the last sync, empty the first time
    fun plan(
        mine: List<SyncRecord>,
        theirsIn: List<SyncRecord>,
        minePoint: Map<String, String>,
        theirPoint: Map<String, String>,
    ): SyncPlan {
        val relinks = matchUp(mine, theirsIn, minePoint.keys + theirPoint.keys)
        val theirs = renamed(theirsIn, relinks)
        // the other side's point speaks of its rows by their old uids
        val theirPointNow = renamedPoint(theirPoint, relinks)

        val mineByKey = mine.associateBy { it.key }
        val theirsByKey = theirs.associateBy { it.key }
        val items = mutableListOf<PlanItem>()

        for (key in LinkedHashSet(mineByKey.keys + theirsByKey.keys)) {
            val m = mineByKey[key]
            val t = theirsByKey[key]
            if (m != null && t != null && m.hash == t.hash) continue
            val any = m ?: t ?: continue
            val mineChanged = m?.hash != minePoint[key]
            val theirChanged = t?.hash != theirPointNow[key]

            fun add(direction: Direction, change: Change, ticked: Boolean, paired: Boolean = false) {
                items += PlanItem(any.kind, any.uid, m, t, direction, change, ticked, paired)
            }

            when {
                m != null && t != null -> when {
                    mineChanged && !theirChanged -> add(Direction.OUT, Change.CHANGED, true)
                    theirChanged && !mineChanged -> add(Direction.IN, Change.CHANGED, true)
                    mineChanged && theirChanged -> {
                        // the newer edit is ticked, a tie goes to the other device like in Prism
                        val mineNewer = (m.long("updated") ?: 0) > (t.long("updated") ?: 0)
                        add(Direction.IN, Change.CHANGED, !mineNewer, paired = true)
                        add(Direction.OUT, Change.CHANGED, mineNewer, paired = true)
                    }
                    // different, but neither changed since the last sync: a change that was unticked, skipped for good
                    else -> Unit
                }
                // only here: deleted over there since the last sync, or new here
                m != null -> if (key in theirPointNow) add(Direction.IN, Change.DELETED, !mineChanged) else add(Direction.OUT, Change.NEW, true)
                // only there: deleted here since the last sync, or new there
                else -> if (key in minePoint) add(Direction.OUT, Change.DELETED, !theirChanged) else add(Direction.IN, Change.NEW, true)
            }
        }
        items.sortWith(compareBy({ Kind.order.indexOf(it.kind) }, { it.recordKey }))
        return SyncPlan(items, relinks, mineByKey.keys, theirsByKey.keys)
    }

    // rows made on both devices before they ever synced, like the same starter pack, become one row
    private fun matchUp(mine: List<SyncRecord>, theirs: List<SyncRecord>, known: Set<String>): List<Relink> {
        val theirKeys = theirs.mapTo(HashSet()) { it.key }
        val myKeys = mine.mapTo(HashSet()) { it.key }
        val onlyMine = mine.filter { it.key !in theirKeys && it.key !in known }
        val onlyTheirs = theirs.filter { it.key !in myKeys && it.key !in known }
        if (onlyMine.isEmpty() || onlyTheirs.isEmpty()) return emptyList()

        val myNames = Naturals(mine)
        val theirNames = Naturals(theirs)
        val relinks = mutableListOf<Relink>()
        for (kind in Kind.order) {
            val waiting = onlyMine.filter { it.kind == kind }.groupBy { myNames.of(it) }.mapValues { it.value.toMutableList() }
            for (record in onlyTheirs.filter { it.kind == kind }) {
                val name = theirNames.of(record) ?: continue
                val match = waiting[name]?.removeFirstOrNull() ?: continue
                relinks += Relink(kind, record.uid, match.uid)
            }
        }
        return relinks
    }

    private fun renamedPoint(point: Map<String, String>, relinks: List<Relink>): Map<String, String> {
        if (relinks.isEmpty()) return point
        val to = relinks.associate { "${it.kind}/${it.from}" to "${it.kind}/${it.to}" }
        return point.mapKeys { (key, _) -> to[key] ?: key }
    }

    // the other side's rows with relinked uids swapped in, including every field pointing at them
    private fun renamed(records: List<SyncRecord>, relinks: List<Relink>): List<SyncRecord> {
        if (relinks.isEmpty()) return records
        val to = relinks.associate { "${it.kind}/${it.from}" to it.to }
        return records.map { record ->
            val uid = to["${record.kind}/${record.uid}"] ?: record.uid
            var fields = record.fields
            for ((field, target) in Kind.links[record.kind].orEmpty()) {
                val old = record.text(field) ?: continue
                to["$target/$old"]?.let { fields = JsonObject(fields + (field to JsonPrimitive(it))) }
            }
            if (uid == record.uid && fields === record.fields) record else SyncRecord(record.kind, uid, fields)
        }
    }

    // what a row is called no matter which device made it, so two copies of the same thing can be spotted
    private class Naturals(records: List<SyncRecord>) {
        private val byKey = records.associateBy { it.key }
        private val memo = HashMap<String, String?>()

        fun of(record: SyncRecord): String? = memo.getOrPut(record.key) { compute(record, 0) }

        private fun parent(kind: String, uid: String?, depth: Int): String =
            uid?.let { byKey["$kind/$it"] }?.let { if (depth > 32) null else compute(it, depth + 1) } ?: "-"

        private fun lower(record: SyncRecord, field: String) = record.text(field)?.trim()?.lowercase().orEmpty()

        private fun compute(r: SyncRecord, depth: Int): String? = when (r.kind) {
            Kind.ITEM -> "${r.text("type")}|${lower(r, "name")}|${parent(Kind.ITEM, r.text("parentId"), depth)}"
            Kind.LOG -> "${parent(Kind.ITEM, r.text("trackerId"), depth)}|${r.text("timestamp")}|${r.text("value")}"
            Kind.SUBJECT -> lower(r, "name")
            Kind.SLOT -> "${parent(Kind.SUBJECT, r.text("subjectId"), depth)}|${r.text("dayOfWeek")}|${r.text("startMinute")}|${r.text("week")}"
            Kind.TERM -> "${lower(r, "name")}|${r.text("startDay")}"
            Kind.EVENT -> "${lower(r, "title")}|${r.text("startsAt")}"
            Kind.TASK -> "${lower(r, "title")}|${r.text("due")}"
            Kind.COUNTDOWN -> "${lower(r, "title")}|${r.text("date")}"
            Kind.ACCOUNT -> lower(r, "name")
            Kind.ENTRY -> "${parent(Kind.ACCOUNT, r.text("accountId"), depth)}|${r.text("day")}|${r.text("amountPence")}|${r.text("created")}"
            Kind.QUICK -> "${parent(Kind.ACCOUNT, r.text("accountId"), depth)}|${lower(r, "name")}"
            Kind.BUDGET -> lower(r, "category")
            Kind.ATTACHMENT -> r.text("name")
            else -> null
        }
    }
}
