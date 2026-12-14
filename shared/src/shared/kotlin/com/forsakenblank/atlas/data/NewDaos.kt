package com.forsakenblank.atlas.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ScoreDao {
    @Query("SELECT * FROM score_games ORDER BY finished, updated DESC")
    fun games(): Flow<List<ScoreGame>>

    @Query("SELECT * FROM score_games WHERE id = :id")
    fun observe(id: Long): Flow<ScoreGame?>

    @Query("SELECT * FROM score_games WHERE id = :id")
    suspend fun get(id: Long): ScoreGame?

    @Upsert
    suspend fun upsert(game: ScoreGame): Long

    @Query("DELETE FROM score_games WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM score_games")
    suspend fun all(): List<ScoreGame>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(games: List<ScoreGame>)

    @Query("DELETE FROM score_games")
    suspend fun clear()
}

@Dao
interface NoteVersionDao {
    @Query("SELECT * FROM note_versions WHERE itemId = :itemId ORDER BY savedAt DESC")
    fun versions(itemId: Long): Flow<List<NoteVersion>>

    @Query("SELECT * FROM note_versions WHERE itemId = :itemId ORDER BY savedAt DESC LIMIT 1")
    suspend fun latest(itemId: Long): NoteVersion?

    @Upsert
    suspend fun upsert(version: NoteVersion): Long

    @Query("DELETE FROM note_versions WHERE id = :id")
    suspend fun delete(id: Long)

    // automatic saves past the newest few are dropped, named ones stay until deleted
    @Query(
        """
        DELETE FROM note_versions WHERE itemId = :itemId AND auto = 1 AND id NOT IN
        (SELECT id FROM note_versions WHERE itemId = :itemId AND auto = 1 ORDER BY savedAt DESC LIMIT :keep)
        """
    )
    suspend fun trimAuto(itemId: Long, keep: Int)

    @Query("SELECT * FROM note_versions")
    suspend fun all(): List<NoteVersion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(versions: List<NoteVersion>)

    @Query("DELETE FROM note_versions")
    suspend fun clear()
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE name = :name")
    suspend fun byName(name: String): Attachment?

    @Query("SELECT * FROM attachments WHERE name = :name")
    fun observe(name: String): Flow<Attachment?>

    @Upsert
    suspend fun upsert(attachment: Attachment): Long

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM attachments")
    suspend fun all(): List<Attachment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(attachments: List<Attachment>)

    @Query("DELETE FROM attachments")
    suspend fun clear()
}

// budgets, bills and savings goals, the planning side of money
@Dao
interface MoneyPlanDao {
    @Query("SELECT * FROM money_budgets ORDER BY category COLLATE NOCASE")
    fun budgets(): Flow<List<MoneyBudget>>

    @Upsert
    suspend fun upsertBudget(budget: MoneyBudget): Long

    @Query("DELETE FROM money_budgets WHERE id = :id")
    suspend fun deleteBudget(id: Long)

    @Query("SELECT * FROM money_bills ORDER BY nextDay, name COLLATE NOCASE")
    fun bills(): Flow<List<MoneyBill>>

    @Query("SELECT * FROM money_bills WHERE id = :id")
    suspend fun bill(id: Long): MoneyBill?

    @Upsert
    suspend fun upsertBill(bill: MoneyBill): Long

    @Query("DELETE FROM money_bills WHERE id = :id")
    suspend fun deleteBill(id: Long)

    @Query("SELECT * FROM savings_goals ORDER BY created")
    fun goals(): Flow<List<SavingsGoal>>

    @Upsert
    suspend fun upsertGoal(goal: SavingsGoal): Long

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    @Query("SELECT * FROM money_budgets") suspend fun allBudgets(): List<MoneyBudget>
    @Query("SELECT * FROM money_bills") suspend fun allBills(): List<MoneyBill>
    @Query("SELECT * FROM savings_goals") suspend fun allGoals(): List<SavingsGoal>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBudgets(rows: List<MoneyBudget>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBills(rows: List<MoneyBill>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertGoals(rows: List<SavingsGoal>)

    @Query("DELETE FROM money_budgets") suspend fun clearBudgets()
    @Query("DELETE FROM money_bills") suspend fun clearBills()
    @Query("DELETE FROM savings_goals") suspend fun clearGoals()
}
