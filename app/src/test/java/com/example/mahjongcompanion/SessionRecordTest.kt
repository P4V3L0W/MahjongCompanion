package com.example.mahjongcompanion

import org.junit.Assert.*
import org.junit.Test

class SessionRecordTest {
    private fun row(payload: String) = SessionRow("s", 100, payload)

    @Test fun legacyPayloadStillDecodes() {
        val payload = """{"names":["A","B","C","D"],"rounds":[[{"type":"com.example.mahjongcompanion.Quad","owner":0,"kind":"HIDDEN"}]]}"""
        val record = row(payload).record() as SessionRecord.Valid
        assertEquals(listOf(Quad(0, Kong.HIDDEN)), record.game.rounds.single())
        assertEquals(6, record.book.single().points(0))
    }

    @Test fun serialNamesStayStable() {
        val payload = Game(rounds = listOf(listOf(Quad(0, Kong.HIDDEN), Win(1, mapOf(2 to Hand())))), createdAt = 1).row("s", 1).payload
        assertTrue(payload.contains("\"type\":\"com.example.mahjongcompanion.Quad\""))
        assertTrue(payload.contains("\"type\":\"com.example.mahjongcompanion.Win\""))
    }

    @Test fun unknownFieldsFromNewerVersionsAreIgnored() {
        assertTrue(row("""{"title":"T","futureField":{"x":1}}""").record() is SessionRecord.Valid)
    }

    @Test fun malformedJsonIsDamaged() {
        assertEquals(SessionRecord.Damaged("s", 100), row("{not json").record())
    }

    @Test fun ruleViolationIsDamaged() {
        val payload = Game(rounds = listOf(listOf(Win(0, mapOf(0 to Hand()))))).row("s", 1).payload
        assertTrue(row(payload).record() is SessionRecord.Damaged)
    }

    @Test fun wrongSeatCountIsDamaged() {
        assertTrue(row("""{"names":["A","B"]}""").record() is SessionRecord.Damaged)
    }
}
