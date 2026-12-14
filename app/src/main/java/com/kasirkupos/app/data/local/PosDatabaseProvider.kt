package com.kasirkupos.app.data.local

import android.content.Context
import androidx.room.Room
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosDatabaseProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @Volatile
    private var database: PosDatabase? = null

    private val _generation = MutableStateFlow(0)
    val generation: StateFlow<Int> = _generation.asStateFlow()

    fun get(): PosDatabase {
        return database ?: synchronized(this) {
            database ?: buildDatabase().also { database = it }
        }
    }

    fun databaseFile(): File = context.getDatabasePath(PosDatabase.DB_NAME)

    fun checkpointFull() {
        synchronized(this) {
            val db = get()
            val writable = db.openHelper.writableDatabase
            writable.query("PRAGMA wal_checkpoint(FULL)").use { cursor ->
                if (cursor.moveToFirst()) {
                    // Consuming the result guarantees SQLite finishes the checkpoint pass
                    cursor.getInt(0)
                }
            }
        }
    }

    fun close() {
        synchronized(this) {
            database?.close()
            database = null
        }
    }

    fun reopen(): PosDatabase {
        return synchronized(this) {
            database?.close()
            database = buildDatabase()
            _generation.value += 1
            database!!
        }
    }

    private fun buildDatabase(): PosDatabase {
        return Room.databaseBuilder(
            context.applicationContext,
            PosDatabase::class.java,
            PosDatabase.DB_NAME,
        )
            .addMigrations(PosDatabase.MIGRATION_1_2, PosDatabase.MIGRATION_2_3)
            .addCallback(PosDatabaseCallback())
            .build()
    }
}
