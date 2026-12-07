package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PairedDeviceDao {
    @Query("SELECT * FROM paired_devices ORDER BY isPinned DESC, lastConnectedAt DESC, id DESC")
    fun observeDevices(): Flow<List<PairedDeviceEntity>>

    @Query("SELECT * FROM paired_devices WHERE addressOrHost = :address LIMIT 1")
    suspend fun findByAddress(address: String): PairedDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(device: PairedDeviceEntity): Long

    @Update
    suspend fun update(device: PairedDeviceEntity)

    @Query("UPDATE paired_devices SET name = :newName WHERE id = :id")
    suspend fun renameById(id: Long, newName: String)

    @Query("DELETE FROM paired_devices WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM paired_devices")
    suspend fun clearAll()
}

@Dao
interface CustomShortcutDao {
    @Query("SELECT * FROM custom_shortcuts ORDER BY sortOrder ASC, id ASC")
    fun observeShortcuts(): Flow<List<CustomShortcutEntity>>

    @Query("SELECT COUNT(*) FROM custom_shortcuts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(shortcut: CustomShortcutEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(shortcuts: List<CustomShortcutEntity>)

    @Update
    suspend fun update(shortcut: CustomShortcutEntity)

    @Query("DELETE FROM custom_shortcuts WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SecurityEventDao {
    @Query("SELECT * FROM security_events ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentEvents(): Flow<List<SecurityEventEntity>>

    @Insert
    suspend fun insert(event: SecurityEventEntity)

    @Query("DELETE FROM security_events")
    suspend fun clearAll()
}

@Dao
interface TvAppDao {
    @Query("SELECT * FROM tv_apps ORDER BY isFavorite DESC, sortOrder ASC, title ASC")
    fun observeApps(): Flow<List<TvAppEntity>>

    @Query("SELECT * FROM tv_apps WHERE appId = :appId LIMIT 1")
    suspend fun findByAppId(appId: String): TvAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: TvAppEntity): Long

    @Query("UPDATE tv_apps SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM tv_apps WHERE id = :id")
    suspend fun deleteById(id: Long)
}
