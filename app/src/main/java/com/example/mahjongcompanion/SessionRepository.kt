package com.example.mahjongcompanion

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface SessionRecord {
    val id: String
    val touched: Long
    data class Valid(override val id: String, override val touched: Long, val game: Game, val book: List<Ledger>) : SessionRecord
    data class Damaged(override val id: String, override val touched: Long) : SessionRecord
}

/** Decodes and replays a stored session; any failure marks it as damaged instead of crashing the UI. */
fun SessionRow.record(): SessionRecord = try {
    val game = game()
    check(game.names.size == seats.size && game.emojis.size == seats.size && game.rounds.isNotEmpty())
    SessionRecord.Valid(id, touched, game, game.replay())
} catch (_: Exception) {
    SessionRecord.Damaged(id, touched)
}

interface SessionRepository {
    suspend fun list(): List<SessionRecord>
    suspend fun save(id: String, game: Game): SessionRecord.Valid
    suspend fun delete(id: String)
}

class RoomSessionRepository(
    private val dao: SessionDao,
    private val worker: CoroutineDispatcher = Dispatchers.Default
) : SessionRepository {
    override suspend fun list() = dao.list().let { rows -> withContext(worker) { rows.map { it.record() } } }
    override suspend fun save(id: String, game: Game): SessionRecord.Valid {
        val row = withContext(worker) { game.row(id) }
        dao.save(row)
        return withContext(worker) { row.record() as? SessionRecord.Valid ?: error("Saved session $id cannot be replayed") }
    }
    override suspend fun delete(id: String) = dao.delete(id)
}
