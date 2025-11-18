// app/src/main/java/com/example/photoclique/PendingUploadDao.kt
package com.example.photoclique

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Room DAO for the pending_uploads table.
 */
@Dao
interface PendingUploadDao {

    /**
     * Inserts a new pending upload.
     * If an entry with the same primary key already exists,
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PendingUploadEntity)

    /**
     * Deletes a single pending upload from the table.
     */
    @Delete
    suspend fun delete(entity: PendingUploadEntity)

    /**
     * Returns all pending uploads ordered by creation time
     */
    @Query("SELECT * FROM pending_uploads ORDER BY createdAt ASC")
    suspend fun getAll(): List<PendingUploadEntity>
}
