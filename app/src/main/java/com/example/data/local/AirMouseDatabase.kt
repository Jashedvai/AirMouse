package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class AirMouseTypeConverters {
    @TypeConverter
    fun fromTransport(value: TransportKind): String = value.name

    @TypeConverter
    fun toTransport(value: String): TransportKind =
        runCatching { TransportKind.valueOf(value) }.getOrDefault(TransportKind.BLUETOOTH_HID)

    @TypeConverter
    fun fromCategory(value: DeviceCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): DeviceCategory =
        runCatching { DeviceCategory.valueOf(value) }.getOrDefault(DeviceCategory.WINDOWS_PC)
}

@Database(
    entities = [
        PairedDeviceEntity::class,
        CustomShortcutEntity::class,
        SecurityEventEntity::class,
        TvAppEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(AirMouseTypeConverters::class)
abstract class AirMouseDatabase : RoomDatabase() {
    abstract fun pairedDeviceDao(): PairedDeviceDao
    abstract fun customShortcutDao(): CustomShortcutDao
    abstract fun securityEventDao(): SecurityEventDao
    abstract fun tvAppDao(): TvAppDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tv_apps` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `appId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `protocolHint` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var INSTANCE: AirMouseDatabase? = null

        fun getInstance(context: Context): AirMouseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AirMouseDatabase::class.java,
                    "airmouse_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
