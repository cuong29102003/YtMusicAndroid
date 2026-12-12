package com.ytmusic.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ytmusic.data.local.entity.LibraryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<LibraryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: LibraryEntity)

    @Query("DELETE FROM library WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM library WHERE type = :type ORDER BY addedAt DESC")
    fun getByType(type: String): Flow<List<LibraryEntity>>

    @Query("SELECT * FROM library ORDER BY addedAt DESC")
    fun getAll(): Flow<List<LibraryEntity>>

    @Query("SELECT * FROM library WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%'")
    fun search(query: String): Flow<List<LibraryEntity>>

    @Query("DELETE FROM library")
    suspend fun clear()
}