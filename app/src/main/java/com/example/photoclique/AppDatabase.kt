package com.example.photoclique

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase   // Used in RoomDatabase.Callback
import java.util.concurrent.Executors
/*	(Gaur, 2025)*/
/**
 * Main Room database for PhotoClique.
 *
 * Currently stores:
 * - PendingUploadEntity (for offline uploads)
 */
@Database(
    entities = [PendingUploadEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    /**
     * DAO to access the pending uploads table.
     */
    abstract fun pendingUploadDao(): PendingUploadDao

    companion object {
        // Singleton instance of the database (visible to all threads)
        @Volatile private var INSTANCE: AppDatabase? = null

        /**
         * Returns the single AppDatabase instance.
         * Creates the database lazily the first time it is requested.
         */
        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                // Double-checked locking to ensure only one instance is created
                INSTANCE ?: build(context).also { INSTANCE = it }
            }

        /**
         * Builds the Room database instance with:
         * - a callback to log create/open events
         * - a query callback to log all SQL
         * - destructive migration (clears data if schema changes)
         */
        private fun build(context: Context): AppDatabase {
            val tag = "Room/Photoclique"
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "photoclique.db"          // Database file name
            )
                // Log when the database is created or opened
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        Log.i(tag, "onCreate(): photoclique.db created")
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        Log.i(tag, "onOpen(): photoclique.db opened")
                    }
                })
                // Log every SQL query executed by Room (for debugging)
                .setQueryCallback({ sql, args ->
                    Log.d(tag, "SQL: $sql | args=$args")
                }, Executors.newSingleThreadExecutor())
                // If schema version changes without a migration, drop & recreate
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
//References
//Gaur, A., 2025. Room Database in Android. [Online]
//Available at: https://medium.com/@anandgaur2207/room-database-in-android-d5f279d4648a
//[Accessed 14 November 2025].


