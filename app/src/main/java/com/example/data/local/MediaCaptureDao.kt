package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaCaptureDao {
  @Query("SELECT * FROM media_captures ORDER BY createdAt DESC")
  fun observeAllCaptures(): Flow<List<MediaCaptureEntity>>

  @Query("SELECT * FROM media_captures WHERE id = :id LIMIT 1")
  suspend fun getCaptureById(id: Long): MediaCaptureEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCapture(capture: MediaCaptureEntity): Long

  @Query("DELETE FROM media_captures WHERE id = :id")
  suspend fun deleteCaptureById(id: Long)
}
