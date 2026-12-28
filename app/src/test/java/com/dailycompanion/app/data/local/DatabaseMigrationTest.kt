package com.dailycompanion.app.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.DriverManager

/**
 * 在真实 SQLite（sqlite-jdbc）上执行 Room 迁移 SQL：
 * 1) 用 v1 的旧表结构建库并插入旧数据；
 * 2) 依次运行 MIGRATION_1_2 / 2_3 / 3_4；
 * 3) 校验最终表结构包含全部实体字段、旧数据保留且新列取到默认值。
 */
class DatabaseMigrationTest {

    private lateinit var conn: Connection

    private fun openV1Database() {
        conn = DriverManager.getConnection("jdbc:sqlite::memory:")
        conn.createStatement().use { st ->
            // v1 的五张表（与 v1 版本 Room 生成脚本一致）
            st.execute(
                "CREATE TABLE IF NOT EXISTS `courses` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `dayOfWeek` INTEGER NOT NULL, " +
                    "`startTime` TEXT NOT NULL, `endTime` TEXT NOT NULL, " +
                    "`location` TEXT NOT NULL, `teacher` TEXT NOT NULL)"
            )
            st.execute(
                "CREATE TABLE IF NOT EXISTS `activity_logs` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`date` TEXT NOT NULL, `time` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, `detail` TEXT NOT NULL, `timestamp` INTEGER NOT NULL)"
            )
            st.execute(
                "CREATE TABLE IF NOT EXISTS `reminders` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `note` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                    "`time` TEXT NOT NULL, `repeatMode` TEXT NOT NULL, " +
                    "`isCompleted` INTEGER NOT NULL, `isEnabled` INTEGER NOT NULL)"
            )
            st.execute(
                "CREATE TABLE IF NOT EXISTS `countdowns` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `targetDate` TEXT NOT NULL, " +
                    "`category` TEXT NOT NULL, `isPinned` INTEGER NOT NULL)"
            )
            st.execute(
                "CREATE TABLE IF NOT EXISTS `blessing_history` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`date` TEXT NOT NULL, `time` TEXT NOT NULL, `triggerType` TEXT NOT NULL, " +
                    "`content` TEXT NOT NULL, `contextSummary` TEXT NOT NULL, " +
                    "`isAiGenerated` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL)"
            )
            // 旧数据
            st.execute(
                "INSERT INTO `courses` (`name`,`dayOfWeek`,`startTime`,`endTime`,`location`,`teacher`) " +
                    "VALUES ('高等数学',1,'08:00','09:40','教一201','李老师')"
            )
            st.execute(
                "INSERT INTO `blessing_history` (`date`,`time`,`triggerType`,`content`,`contextSummary`,`isAiGenerated`,`timestamp`) " +
                    "VALUES ('2026-09-07','08:00','WORK_START','旧版祝福','北京 晴','1',1000)"
            )
        }
    }

    /** 用动态代理把迁移中的 execSQL 转交给真实 JDBC 连接。 */
    private fun applyMigration(migration: Migration) {
        val fakeDb = Proxy.newProxyInstance(
            SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            when (method.name) {
                "execSQL" -> {
                    val sql = args?.firstOrNull() as? String
                        ?: throw IllegalArgumentException("execSQL expects SQL string")
                    conn.createStatement().use { it.execute(sql) }
                    null
                }
                "toString" -> "FakeSupportSQLiteDatabase"
                "hashCode" -> System.identityHashCode(method)
                "equals" -> false
                else -> defaultValue(method.returnType)
            }
        } as SupportSQLiteDatabase
        migration.migrate(fakeDb)
    }

    private fun defaultValue(type: Class<*>): Any? = when (type) {
        java.lang.Boolean.TYPE -> false
        java.lang.Byte.TYPE -> 0.toByte()
        java.lang.Short.TYPE -> 0.toShort()
        java.lang.Integer.TYPE -> 0
        java.lang.Long.TYPE -> 0L
        java.lang.Float.TYPE -> 0f
        java.lang.Double.TYPE -> 0.0
        java.lang.Character.TYPE -> '\u0000'
        else -> null
    }

    private fun tableExists(name: String): Boolean {
        conn.prepareStatement("SELECT name FROM sqlite_master WHERE type='table' AND name=?").use { ps ->
            ps.setString(1, name)
            ps.executeQuery().use { rs -> return rs.next() }
        }
    }

    /** 返回列名 -> 默认值（PRAGMA 的 dflt_value 原样字符串，无默认值为 null）。 */
    private fun columns(table: String): Map<String, String?> {
        val result = LinkedHashMap<String, String?>()
        conn.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info(`$table`)").use { rs ->
                while (rs.next()) {
                    result[rs.getString("name")] = rs.getString("dflt_value")
                }
            }
        }
        return result
    }

    private fun migrateToLatest() {
        applyMigration(AppDatabase.MIGRATION_1_2)
        applyMigration(AppDatabase.MIGRATION_2_3)
        applyMigration(AppDatabase.MIGRATION_3_4)
    }

    @Test
    fun migrations_createV2TablesAndPreserveOldRows() {
        openV1Database()
        migrateToLatest()

        assertTrue(tableExists("daily_health"))
        assertTrue(tableExists("weekly_reports"))

        // v1 旧课程保留，新列取得默认值
        conn.createStatement().use { st ->
            st.executeQuery("SELECT name, weekStart, weekEnd, weekType FROM courses").use { rs ->
                assertTrue(rs.next())
                assertEquals("高等数学", rs.getString("name"))
                assertEquals(1, rs.getInt("weekStart"))
                assertEquals(16, rs.getInt("weekEnd"))
                assertEquals("ALL", rs.getString("weekType"))
            }
        }

        // v1 旧祝福保留，feedback/style/actionsJson 默认空串
        conn.createStatement().use { st ->
            st.executeQuery("SELECT content, feedback, style, actionsJson FROM blessing_history").use { rs ->
                assertTrue(rs.next())
                assertEquals("旧版祝福", rs.getString("content"))
                assertEquals("", rs.getString("feedback"))
                assertEquals("", rs.getString("style"))
                assertEquals("", rs.getString("actionsJson"))
            }
        }
    }

    @Test
    fun migrations_produceAllEntityColumnsWithDefaults() {
        openV1Database()
        migrateToLatest()

        val courseCols = columns("courses")
        listOf("id", "name", "dayOfWeek", "startTime", "endTime", "location", "teacher", "weekStart", "weekEnd", "weekType")
            .forEach { assertTrue("courses 缺少列 $it", courseCols.containsKey(it)) }
        assertEquals("1", courseCols["weekStart"])
        assertEquals("16", courseCols["weekEnd"])
        assertEquals("'ALL'", courseCols["weekType"])

        val blessingCols = columns("blessing_history")
        listOf("id", "date", "time", "triggerType", "content", "contextSummary", "isAiGenerated", "timestamp", "feedback", "style", "actionsJson")
            .forEach { assertTrue("blessing_history 缺少列 $it", blessingCols.containsKey(it)) }
        assertEquals("''", blessingCols["feedback"])
        assertEquals("''", blessingCols["style"])
        assertEquals("''", blessingCols["actionsJson"])

        val healthCols = columns("daily_health")
        listOf(
            "date", "steps", "sleepHours", "exerciseMinutes", "avgHeartRate", "sourceLabel", "updatedAt",
            "deepSleepHours", "lightSleepHours", "remSleepHours", "awakeHours"
        ).forEach { assertTrue("daily_health 缺少列 $it", healthCols.containsKey(it)) }
        assertEquals("0", healthCols["deepSleepHours"])
        assertEquals("0", healthCols["lightSleepHours"])
        assertEquals("0", healthCols["remSleepHours"])
        assertEquals("0", healthCols["awakeHours"])

        val reportCols = columns("weekly_reports")
        listOf("weekStart", "weekEnd", "content", "isAiGenerated", "createdAt")
            .forEach { assertTrue("weekly_reports 缺少列 $it", reportCols.containsKey(it)) }
    }

    @Test
    fun migrations_allowWritingNewColumnsAfterUpgrade() {
        openV1Database()
        migrateToLatest()

        conn.createStatement().use { st ->
            st.execute(
                "INSERT INTO `blessing_history` (`date`,`time`,`triggerType`,`content`,`contextSummary`,`isAiGenerated`,`timestamp`,`feedback`,`style`,`actionsJson`) " +
                    "VALUES ('2026-12-27','09:00','MANUAL','新祝福','','0',2000,'useful','温暖治愈','[]')"
            )
            st.execute(
                "INSERT INTO `daily_health` (`date`,`steps`,`sleepHours`,`exerciseMinutes`,`avgHeartRate`,`sourceLabel`,`updatedAt`,`deepSleepHours`,`lightSleepHours`,`remSleepHours`,`awakeHours`) " +
                    "VALUES ('2026-12-27',5000,7.5,30,72,'Health Connect',3000,1.8,3.9,1.5,0.3)"
            )
        }
        conn.createStatement().use { st ->
            st.executeQuery("SELECT feedback, style FROM blessing_history WHERE date='2026-12-27'").use { rs ->
                assertTrue(rs.next())
                assertEquals("useful", rs.getString("feedback"))
                assertEquals("温暖治愈", rs.getString("style"))
            }
            st.executeQuery("SELECT deepSleepHours, awakeHours FROM daily_health WHERE date='2026-12-27'").use { rs ->
                assertTrue(rs.next())
                assertEquals(1.8, rs.getDouble("deepSleepHours"), 0.001)
                assertEquals(0.3, rs.getDouble("awakeHours"), 0.001)
            }
        }
        assertFalse(tableExists("non_existent_table"))
    }
}
