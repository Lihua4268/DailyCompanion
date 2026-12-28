package com.dailycompanion.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CourseEntity::class,
        ActivityLogEntity::class,
        ReminderEntity::class,
        CountdownEntity::class,
        BlessingHistoryEntity::class,
        DailyHealthEntity::class,
        WeeklyReportEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun dao(): AppDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /** v1 -> v2：祝福反馈字段、每日健康快照表、每周洞察缓存表。保留用户已有数据。 */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `blessing_history` ADD COLUMN `feedback` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `daily_health` (" +
                        "`date` TEXT NOT NULL, " +
                        "`steps` INTEGER NOT NULL, " +
                        "`sleepHours` REAL NOT NULL, " +
                        "`exerciseMinutes` INTEGER NOT NULL, " +
                        "`avgHeartRate` INTEGER NOT NULL, " +
                        "`sourceLabel` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `weekly_reports` (" +
                        "`weekStart` TEXT NOT NULL, " +
                        "`weekEnd` TEXT NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`isAiGenerated` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`weekStart`))"
                )
            }
        }

        /** v2 -> v3：课程增加教学周字段（默认 1-16 周全部）。 */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `courses` ADD COLUMN `weekStart` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `courses` ADD COLUMN `weekEnd` INTEGER NOT NULL DEFAULT 16")
                db.execSQL("ALTER TABLE `courses` ADD COLUMN `weekType` TEXT NOT NULL DEFAULT 'ALL'")
            }
        }

        /** v3 -> v4：祝福增加风格/可执行建议字段，每日健康增加睡眠分期字段。 */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `blessing_history` ADD COLUMN `style` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `blessing_history` ADD COLUMN `actionsJson` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `daily_health` ADD COLUMN `deepSleepHours` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `daily_health` ADD COLUMN `lightSleepHours` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `daily_health` ADD COLUMN `remSleepHours` REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `daily_health` ADD COLUMN `awakeHours` REAL NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "daily_companion.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
