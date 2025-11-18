// app/src/main/java/com/example/photoclique/OfflineUploadRepository.kt
package com.example.photoclique

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repository that manages offline image uploads.
 *
 * Responsibilities:
 * - Queue uploads in a local Room table (PendingUploadEntity)
 * - Later drain the queue and push items to Firebase
 * - Log album activity for each successful upload
 */
class OfflineUploadRepository(
    private val dao: PendingUploadDao,
    private val api: FirebaseRestService,
    @Suppress("unused") private val appContext: Context
) {

    /**
     * Adds one pending upload item to the local queue.
     *
     * Runs on Dispatchers.IO since it's a DB write.
     */
    suspend fun enqueue(entity: PendingUploadEntity) = withContext(Dispatchers.IO) {
        dao.insert(entity)
    }

    /**
     * Attempts to upload all queued items to Firebase and
     * deletes each item from the queue on success.
     *
     * - Safe to call multiple times (idempotent in practice).
     * - If any item fails to upload, it is left in the DB so that
     *   WorkManager can retry later.
     */
    suspend fun drainQueue() = withContext(Dispatchers.IO) {
        val items = dao.getAll()
        for (item in items) {
            try {
                // 1) Upload image to Firebase
                val now = System.currentTimeMillis()
                val imageId = now.toString()
                api.putImage(
                    albumId = item.albumId,
                    imageId = imageId,
                    image = AlbumImage(
                        albumImageId = imageId,
                        albumId = item.albumId,
                        uploaderUserEmail = item.uploaderEmail,
                        imageDescription = item.description,
                        imageBase64 = item.base64,
                        createdAt = item.createdAt
                    )
                )

                // 2) Log an "upload" activity event for this album
                api.putActivity(
                    albumId = item.albumId,
                    eventId = "ev_$now",
                    event = AlbumActivityEvent(
                        eventId = "ev_$now",
                        albumId = item.albumId,
                        type = "upload",
                        actorEmail = item.uploaderEmail,
                        message = "${item.uploaderEmail} added a memory to your album",
                        createdAt = now
                    )
                )

                // 3) Remove from local queue once both calls succeed
                dao.delete(item)
            } catch (_: Exception) {
                // On failure, leave the item in the queue
                // WorkManager / drainQueue will try again later
            }
        }
    }
}
