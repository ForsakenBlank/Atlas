package com.forsakenblank.atlas.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Update
import androidx.room.Query

// every row that syncs gets a name that is the same on every device, ids from autoincrement are not
@Entity(tableName = "sync_ids", primaryKeys = ["kind", "localId"], indices = [Index(value = ["kind", "uid"], unique = true)])
data class SyncId(
    val kind: String,
    val localId: Long,
    val uid: String,
)

// what everything looked like right after the last sync with one other device,
// so the next sync can tell what changed on each side since then
@Entity(tableName = "sync_peers")
data class SyncPeer(
    @androidx.room.PrimaryKey val peerId: String,
    val name: String,
    val kind: String,
    val lastSync: Long,
    val address: String? = null,
    val baseline: String = "{}", // json of uid to fingerprint
)

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_ids")
    suspend fun allIds(): List<SyncId>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIds(ids: List<SyncId>)

    @Query("DELETE FROM sync_ids WHERE kind = :kind AND localId = :localId")
    suspend fun forgetId(kind: String, localId: Long)

    @Query("DELETE FROM sync_ids WHERE kind = :kind AND uid = :uid")
    suspend fun forgetUid(kind: String, uid: String)

    @Query("SELECT * FROM sync_peers ORDER BY lastSync DESC")
    fun peers(): kotlinx.coroutines.flow.Flow<List<SyncPeer>>

    @Query("SELECT * FROM sync_peers WHERE peerId = :peerId")
    suspend fun peer(peerId: String): SyncPeer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePeer(peer: SyncPeer)

    @Query("DELETE FROM sync_peers WHERE peerId = :peerId")
    suspend fun forgetPeer(peerId: String)

    // sync writes rows straight in, with ids it already knows. nothing here relies on @Upsert, which decides
    // between insert and update by reading sqlite's error text: rows that other rows hang off (items, subjects,
    // accounts) are updated or inserted, the rest are replaced, which never touches another table
    @Insert suspend fun insertItem(item: Item): Long
    @Update suspend fun updateItem(item: Item): Int
    @Insert suspend fun insertSubject(subject: Subject): Long
    @Update suspend fun updateSubject(subject: Subject): Int
    @Insert suspend fun insertAccount(account: MoneyAccount): Long
    @Update suspend fun updateAccount(account: MoneyAccount): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun note(body: NoteBody)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun sheet(body: SheetBody)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun tracker(tracker: Tracker)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun log(entry: LogEntry): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun event(event: Event): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun task(task: Task): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun slot(slot: TimetableSlot): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun term(term: Term): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun countdown(countdown: Countdown): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun entry(entry: MoneyEntry): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun quick(quick: MoneyQuick): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun dayNote(note: DayNote)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun game(game: ScoreGame): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun version(version: NoteVersion): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun attachment(attachment: Attachment): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun budget(budget: MoneyBudget): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun bill(bill: MoneyBill): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun goal(goal: SavingsGoal): Long

    // a uid names one row: a row that held it before, or another uid for this row, makes way
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putIds(ids: List<SyncId>)

    // sync_ids can still name a row that was deleted since, so a link is only trusted once the row is there
    @Query("SELECT EXISTS(SELECT 1 FROM items WHERE id = :id)") suspend fun hasItem(id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM subjects WHERE id = :id)") suspend fun hasSubject(id: Long): Boolean
    @Query("SELECT EXISTS(SELECT 1 FROM money_accounts WHERE id = :id)") suspend fun hasAccount(id: Long): Boolean

    @Query("DELETE FROM trackers WHERE itemId = :itemId") suspend fun dropTracker(itemId: Long)
    @Query("DELETE FROM note_bodies WHERE itemId = :itemId") suspend fun dropNote(itemId: Long)
    @Query("DELETE FROM sheets WHERE itemId = :itemId") suspend fun dropSheet(itemId: Long)
    @Query("DELETE FROM item_tags WHERE itemId = :itemId") suspend fun dropTags(itemId: Long)
    @Query("SELECT id FROM tags WHERE name = :name") suspend fun tagId(name: String): Long?
    @Query("INSERT OR IGNORE INTO tags (name) VALUES (:name)") suspend fun newTag(name: String)
    @Query("INSERT OR IGNORE INTO item_tags (itemId, tagId) VALUES (:itemId, :tagId)") suspend fun linkTag(itemId: Long, tagId: Long)

    @Query("DELETE FROM items WHERE id = :id") suspend fun deleteItem(id: Long)
    @Query("DELETE FROM log_entries WHERE id = :id") suspend fun deleteLog(id: Long)
    @Query("DELETE FROM events WHERE id = :id") suspend fun deleteEvent(id: Long)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("DELETE FROM subjects WHERE id = :id") suspend fun deleteSubject(id: Long)
    @Query("DELETE FROM timetable_slots WHERE id = :id") suspend fun deleteSlot(id: Long)
    @Query("DELETE FROM terms WHERE id = :id") suspend fun deleteTerm(id: Long)
    @Query("DELETE FROM countdowns WHERE id = :id") suspend fun deleteCountdown(id: Long)
    @Query("DELETE FROM money_accounts WHERE id = :id") suspend fun deleteAccount(id: Long)
    @Query("DELETE FROM money_entries WHERE id = :id") suspend fun deleteEntry(id: Long)
    @Query("DELETE FROM money_quick WHERE id = :id") suspend fun deleteQuick(id: Long)
    @Query("DELETE FROM day_notes WHERE day = :day") suspend fun deleteDayNote(day: Long)
    @Query("DELETE FROM score_games WHERE id = :id") suspend fun deleteGame(id: Long)
    @Query("DELETE FROM note_versions WHERE id = :id") suspend fun deleteVersion(id: Long)
    @Query("DELETE FROM attachments WHERE id = :id") suspend fun deleteAttachment(id: Long)
    @Query("DELETE FROM money_budgets WHERE id = :id") suspend fun deleteBudget(id: Long)
    @Query("DELETE FROM money_bills WHERE id = :id") suspend fun deleteBill(id: Long)
    @Query("DELETE FROM savings_goals WHERE id = :id") suspend fun deleteGoal(id: Long)
}
