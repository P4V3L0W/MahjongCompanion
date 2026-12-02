package com.example.mahjongcompanion

import android.content.Context
import androidx.room.*
import kotlinx.serialization.json.Json

@Entity data class SessionRow(@PrimaryKey val id: String, val touched: Long, val payload: String)
@Dao interface SessionDao {
    @Query("SELECT * FROM SessionRow ORDER BY touched DESC") suspend fun list(): List<SessionRow>
    @Upsert suspend fun save(row: SessionRow)
}
@Database(entities = [SessionRow::class], version = 1, exportSchema = false)
abstract class Store: RoomDatabase() {
    abstract fun sessions(): SessionDao
    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context): Store = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, Store::class.java, "tische.db").build().also { instance = it }
        }
    }
}
fun SessionRow.game(): Game = Json.decodeFromString<Game>(payload).let { game ->
    if (game.createdAt == 0L) game.copy(createdAt = touched) else game
}
fun Game.row(id: String, now: Long = System.currentTimeMillis()) = SessionRow(
    id, now, Json.encodeToString(if (createdAt == 0L) copy(createdAt = now) else this)
)
