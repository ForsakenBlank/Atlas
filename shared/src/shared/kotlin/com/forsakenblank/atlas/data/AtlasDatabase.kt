package com.forsakenblank.atlas.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.forsakenblank.atlas.platform.sqlMigration

class Converters {
    @TypeConverter
    fun itemTypeToString(type: ItemType): String = type.name

    @TypeConverter
    fun stringToItemType(value: String): ItemType = ItemType.valueOf(value)

    @TypeConverter
    fun trackerKindToString(kind: TrackerKind): String = kind.name

    @TypeConverter
    fun stringToTrackerKind(value: String): TrackerKind = TrackerKind.valueOf(value)

    @TypeConverter
    fun aggregateToString(aggregate: Aggregate?): String? = aggregate?.name

    @TypeConverter
    fun stringToAggregate(value: String?): Aggregate? = value?.let { runCatching { Aggregate.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun repeatToString(repeat: Repeat): String = repeat.name

    @TypeConverter
    fun stringToRepeat(value: String): Repeat = runCatching { Repeat.valueOf(value) }.getOrDefault(Repeat.NONE)

    @TypeConverter
    fun countdownKindToString(kind: CountdownKind): String = kind.name

    @TypeConverter
    fun stringToCountdownKind(value: String): CountdownKind = runCatching { CountdownKind.valueOf(value) }.getOrDefault(CountdownKind.OTHER)
}

@Database(
    entities = [
        Item::class, NoteBody::class, Tracker::class, LogEntry::class, Tag::class, ItemTag::class,
        Event::class, Task::class, Subject::class, TimetableSlot::class, Term::class,
        SheetBody::class, Countdown::class, MoneyAccount::class, MoneyEntry::class, MoneyQuick::class, DayNote::class,
        SyncId::class, SyncPeer::class,
        ScoreGame::class, NoteVersion::class, Attachment::class, MoneyBudget::class, MoneyBill::class, SavingsGoal::class,
    ],
    version = 10,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun items(): ItemDao
    abstract fun notes(): NoteDao
    abstract fun trackers(): TrackerDao
    abstract fun tags(): TagDao
    abstract fun events(): EventDao
    abstract fun tasks(): TaskDao
    abstract fun timetable(): TimetableDao
    abstract fun sheets(): SheetDao
    abstract fun countdowns(): CountdownDao
    abstract fun money(): MoneyDao
    abstract fun dayNotes(): DayNoteDao
    abstract fun sync(): SyncDao
    abstract fun scores(): ScoreDao
    abstract fun noteVersions(): NoteVersionDao
    abstract fun attachments(): AttachmentDao
    abstract fun plans(): MoneyPlanDao

    companion object {
        // version 2 adds the calendar, tasks, timetable and number tracker settings
        private val MIGRATION_1_2 = sqlMigration(
            1, 2,
            listOf(
                "ALTER TABLE `trackers` ADD COLUMN `aggregate` TEXT",
                "CREATE TABLE IF NOT EXISTS `events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `startsAt` INTEGER NOT NULL, `endsAt` INTEGER NOT NULL, " +
                    "`allDay` INTEGER NOT NULL, `color` INTEGER, `location` TEXT, `notes` TEXT, " +
                    "`repeatRule` TEXT NOT NULL, `repeatUntil` INTEGER, `created` INTEGER NOT NULL)",
                "CREATE INDEX IF NOT EXISTS `index_events_startsAt` ON `events` (`startsAt`)",
                "CREATE TABLE IF NOT EXISTS `tasks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `notes` TEXT, `due` INTEGER, `priority` INTEGER NOT NULL, " +
                    "`done` INTEGER NOT NULL, `doneAt` INTEGER, `repeatRule` TEXT NOT NULL, " +
                    "`subjectId` INTEGER, `created` INTEGER NOT NULL)",
                "CREATE INDEX IF NOT EXISTS `index_tasks_due` ON `tasks` (`due`)",
                "CREATE INDEX IF NOT EXISTS `index_tasks_subjectId` ON `tasks` (`subjectId`)",
                "CREATE TABLE IF NOT EXISTS `subjects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `color` INTEGER, `teacher` TEXT, `room` TEXT, `notes` TEXT, `folderId` INTEGER)",
                "CREATE TABLE IF NOT EXISTS `timetable_slots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`subjectId` INTEGER NOT NULL, `dayOfWeek` INTEGER NOT NULL, `startMinute` INTEGER NOT NULL, " +
                    "`endMinute` INTEGER NOT NULL, `week` INTEGER NOT NULL, `kind` TEXT, `room` TEXT, " +
                    "FOREIGN KEY(`subjectId`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_timetable_slots_subjectId` ON `timetable_slots` (`subjectId`)",
                "CREATE TABLE IF NOT EXISTS `terms` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `startDay` INTEGER NOT NULL, `endDay` INTEGER NOT NULL)",
            ),
        )

        // version 3 adds sheets, countdowns and reminder settings on events and tasks
        private val MIGRATION_2_3 = sqlMigration(
            2, 3,
            listOf(
                "CREATE TABLE IF NOT EXISTS `sheets` (`itemId` INTEGER NOT NULL, `json` TEXT NOT NULL, PRIMARY KEY(`itemId`), " +
                    "FOREIGN KEY(`itemId`) REFERENCES `items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE TABLE IF NOT EXISTS `countdowns` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `date` INTEGER NOT NULL, `kind` TEXT NOT NULL, `yearly` INTEGER NOT NULL, " +
                    "`yearKnown` INTEGER NOT NULL, `countUp` INTEGER NOT NULL, `color` INTEGER, `emoji` TEXT, `note` TEXT, " +
                    "`pinned` INTEGER NOT NULL, `showOnCalendar` INTEGER NOT NULL, `remind` INTEGER NOT NULL, `created` INTEGER NOT NULL)",
                "ALTER TABLE `events` ADD COLUMN `reminderMinutes` INTEGER",
                "ALTER TABLE `tasks` ADD COLUMN `remind` INTEGER NOT NULL DEFAULT 1",
            ),
        )

        // version 4 adds the money accounts and their entries
        private val MIGRATION_3_4 = sqlMigration(
            3, 4,
            listOf(
                "CREATE TABLE IF NOT EXISTS `money_accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `openingPence` INTEGER NOT NULL, `color` INTEGER, " +
                    "`sortOrder` INTEGER NOT NULL, `created` INTEGER NOT NULL)",
                "CREATE TABLE IF NOT EXISTS `money_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`accountId` INTEGER NOT NULL, `day` INTEGER NOT NULL, `amountPence` INTEGER NOT NULL, " +
                    "`category` TEXT, `note` TEXT, `transferId` INTEGER, `created` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`accountId`) REFERENCES `money_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_money_entries_accountId` ON `money_entries` (`accountId`)",
                "CREATE INDEX IF NOT EXISTS `index_money_entries_day` ON `money_entries` (`day`)",
            ),
        )

        // version 5 lets a money entry be a past record that does not touch the balance and adds quick adds
        private val MIGRATION_4_5 = sqlMigration(
            4, 5,
            listOf(
                "ALTER TABLE `money_entries` ADD COLUMN `historical` INTEGER NOT NULL DEFAULT 0",
                "CREATE TABLE IF NOT EXISTS `money_quick` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`accountId` INTEGER NOT NULL, `name` TEXT NOT NULL, `amountPence` INTEGER NOT NULL, " +
                    "`category` TEXT, `note` TEXT, `sortOrder` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`accountId`) REFERENCES `money_accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_money_quick_accountId` ON `money_quick` (`accountId`)",
            ),
        )

        // version 6 adds a calendar switch on trackers and notes for single days
        private val MIGRATION_5_6 = sqlMigration(
            5, 6,
            listOf(
                "ALTER TABLE `trackers` ADD COLUMN `showOnCalendar` INTEGER NOT NULL DEFAULT 1",
                "CREATE TABLE IF NOT EXISTS `day_notes` (`day` INTEGER PRIMARY KEY NOT NULL, " +
                    "`text` TEXT NOT NULL, `updated` INTEGER NOT NULL)",
            ),
        )

        // version 7 adds what wi-fi sync needs to match rows up between devices
        private val MIGRATION_6_7 = sqlMigration(
            6, 7,
            listOf(
                "CREATE TABLE IF NOT EXISTS `sync_ids` (`kind` TEXT NOT NULL, `localId` INTEGER NOT NULL, `uid` TEXT NOT NULL, " +
                    "PRIMARY KEY(`kind`, `localId`))",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_sync_ids_kind_uid` ON `sync_ids` (`kind`, `uid`)",
                "CREATE TABLE IF NOT EXISTS `sync_peers` (`peerId` TEXT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                    "`lastSync` INTEGER NOT NULL, `address` TEXT, `baseline` TEXT NOT NULL, PRIMARY KEY(`peerId`))",
            ),
        )

        // version 8 gives a day a mood, the journal writes it next to the day's note
        private val MIGRATION_7_8 = sqlMigration(7, 8, listOf("ALTER TABLE `day_notes` ADD COLUMN `mood` INTEGER"))

        // version 9 lets one date of a repeating event be taken out, and a note be markdown
        private val MIGRATION_8_9 = sqlMigration(
            8, 9,
            listOf(
                "ALTER TABLE `events` ADD COLUMN `skippedDays` TEXT",
                "ALTER TABLE `note_bodies` ADD COLUMN `markdown` INTEGER NOT NULL DEFAULT 0",
            ),
        )

        // version 10 adds the score counter, note history, pictures in notes, budgets, bills, savings goals,
        // subtasks and the task board and planner, and tracker goals per week or month, reminders and groups
        private val MIGRATION_9_10 = sqlMigration(
            9, 10,
            listOf(
                "ALTER TABLE `trackers` ADD COLUMN `goalPeriod` TEXT",
                "ALTER TABLE `trackers` ADD COLUMN `reminders` TEXT",
                "ALTER TABLE `trackers` ADD COLUMN `groupName` TEXT",
                "ALTER TABLE `tasks` ADD COLUMN `parentId` INTEGER",
                "ALTER TABLE `tasks` ADD COLUMN `stage` INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE `tasks` ADD COLUMN `planStart` INTEGER",
                "ALTER TABLE `tasks` ADD COLUMN `planMinutes` INTEGER",
                "ALTER TABLE `tasks` ADD COLUMN `history` TEXT",
                "CREATE TABLE IF NOT EXISTS `score_games` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `json` TEXT NOT NULL, `finished` INTEGER NOT NULL, " +
                    "`created` INTEGER NOT NULL, `updated` INTEGER NOT NULL)",
                "CREATE TABLE IF NOT EXISTS `note_versions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`itemId` INTEGER NOT NULL, `title` TEXT NOT NULL, `text` TEXT NOT NULL, `label` TEXT, " +
                    "`auto` INTEGER NOT NULL, `savedAt` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`itemId`) REFERENCES `items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
                "CREATE INDEX IF NOT EXISTS `index_note_versions_itemId` ON `note_versions` (`itemId`)",
                "CREATE TABLE IF NOT EXISTS `attachments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `mime` TEXT NOT NULL, `data` TEXT NOT NULL, `created` INTEGER NOT NULL)",
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_attachments_name` ON `attachments` (`name`)",
                "CREATE TABLE IF NOT EXISTS `money_budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`category` TEXT NOT NULL, `limitPence` INTEGER NOT NULL, `created` INTEGER NOT NULL)",
                "CREATE TABLE IF NOT EXISTS `money_bills` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `amountPence` INTEGER NOT NULL, `accountId` INTEGER, `category` TEXT, " +
                    "`repeatRule` TEXT NOT NULL, `nextDay` INTEGER NOT NULL, `remind` INTEGER NOT NULL, `created` INTEGER NOT NULL)",
                "CREATE INDEX IF NOT EXISTS `index_money_bills_accountId` ON `money_bills` (`accountId`)",
                "CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `targetPence` INTEGER NOT NULL, `savedPence` INTEGER NOT NULL, " +
                    "`accountId` INTEGER, `color` INTEGER, `deadline` INTEGER, `created` INTEGER NOT NULL)",
                "CREATE INDEX IF NOT EXISTS `index_savings_goals_accountId` ON `savings_goals` (`accountId`)",
            ),
        )

        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9,
            MIGRATION_9_10,
        )
    }
}

// a fresh install only gets an inbox, the starter pack picker adds everything else
fun starterSql(): List<String> {
    val now = System.currentTimeMillis()
    return listOf(
        "INSERT INTO items (id, type, parentId, name, sortOrder, pinned, created, updated, archived) " +
            "VALUES (1, 'FOLDER', NULL, 'Inbox', 0, 0, $now, $now, 0)",
    )
}
