package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalBookmarkDao {
    @Query("SELECT * FROM local_bookmarks ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<LocalBookmarkRow>>

    @Query("SELECT * FROM local_bookmarks WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): LocalBookmarkRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: LocalBookmarkRow)

    @Query("DELETE FROM local_bookmarks WHERE slug = :slug")
    suspend fun deleteBySlug(slug: String)
}

@Dao
interface LocalHistoryDao {
    @Query("SELECT * FROM local_history ORDER BY updatedAtMs DESC")
    fun observeAll(): Flow<List<LocalHistoryRow>>

    @Query("SELECT * FROM local_history WHERE slug = :slug LIMIT 1")
    suspend fun getBySlug(slug: String): LocalHistoryRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: LocalHistoryRow)

    @Query("DELETE FROM local_history WHERE slug = :slug")
    suspend fun deleteBySlug(slug: String)

    @Query("DELETE FROM local_history")
    suspend fun clearAll()
}

@Dao
interface LocalDomainDao {
    @Query("SELECT * FROM local_domains ORDER BY name ASC")
    fun observeAll(): Flow<List<LocalDomainRow>>

    @Query("SELECT * FROM local_domains WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): LocalDomainRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: LocalDomainRow)

    @Query("DELETE FROM local_domains WHERE resolverLink = 1 OR id = 'hh3d_ee' OR name LIKE 'Tự dò%'")
    suspend fun deleteAutoDetected()

    @Query("DELETE FROM local_domains WHERE id = :id")
    suspend fun deleteById(id: String)
}
