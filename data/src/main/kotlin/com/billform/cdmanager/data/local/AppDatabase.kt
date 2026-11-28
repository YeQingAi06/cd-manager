package com.billform.cdmanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [CertificateEntity::class, SyncTombstoneEntity::class],
    version = 4,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun certificateDao(): CertificateDao

    abstract fun syncTombstoneDao(): SyncTombstoneDao

    companion object {
        private const val DB_NAME = "cdmanager.db"

        /** v1 → v2：新增删除墓碑表（云同步所需，R27）。 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sync_tombstone` (" +
                        "`certificateId` TEXT NOT NULL, " +
                        "`deletedAt` TEXT NOT NULL, " +
                        "PRIMARY KEY(`certificateId`))"
                )
            }
        }

        /** v2 → v3：新增存储年限列，并按存入/到期日期回填既有数据（R38）。 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `certificate` ADD COLUMN `termYears` INTEGER")
                // 完整整年数（向下取整）：年份差减去「到期月日早于存入月日」的一年
                db.execSQL(
                    "UPDATE `certificate` SET `termYears` = " +
                        "CAST(strftime('%Y', `maturityDate`) AS INTEGER) - " +
                        "CAST(strftime('%Y', `depositDate`) AS INTEGER) - " +
                        "CASE WHEN strftime('%m-%d', `maturityDate`) < " +
                        "strftime('%m-%d', `depositDate`) THEN 1 ELSE 0 END"
                )
                // 不足 1 年或超出上限的行保持为空（界面显示「—」，R35）
                db.execSQL("UPDATE `certificate` SET `termYears` = NULL WHERE `termYears` < 1 OR `termYears` > 50")
            }
        }

        /** v3 → v4：新增「是否自动转存」列，历史数据默认否。 */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `certificate` ADD COLUMN `autoRenew` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
    }
}
