package com.example.mahjongcompanion

import android.content.Context
import androidx.room.*
import kotlinx.serialization.json.Json

@Entity data class SessionRow(@PrimaryKey val id: String, val touched: Long, val payload: String)
@Dao interface SessionDao {
    @Query("SELECT * FROM SessionRow ORDER BY touched DESC") suspend fun list(): List<SessionRow>
    @Upsert suspend fun save(row: SessionRow)
    @Query("DELETE FROM SessionRow WHERE id = :id") suspend fun delete(id: String)
}
@Database(entities = [SessionRow::class], version = 1, exportSchema = true)
abstract class Store: RoomDatabase() {
    abstract fun sessions(): SessionDao
    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, Store::class.java, "tische.db").build().also { instance = it }
        }
    }
}

/** Tolerates fields written by newer app versions so older installs can still read them. */
val sessionJson = Json { ignoreUnknownKeys = true }

fun SessionRow.game(): Game = sessionJson.decodeFromString<Game>(payload).let { game ->
    if (game.createdAt == 0L) game.copy(createdAt = touched) else game
}
fun Game.row(id: String, now: Long = System.currentTimeMillis()) = SessionRow(
    id, now, sessionJson.encodeToString(if (createdAt == 0L) copy(createdAt = now) else this)
)
