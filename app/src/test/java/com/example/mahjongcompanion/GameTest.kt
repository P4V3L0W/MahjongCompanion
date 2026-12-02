package com.example.mahjongcompanion

import org.junit.Assert.*
import org.junit.Test

class GameTest {
    private fun play(vararg events: Event) = Game(rounds=listOf(events.toList())).replay().single().also { ledger -> assertEquals(0,seats.sumOf(ledger::points)) }
    private fun won(payer: Int?, vararg seats: Int) = Win(payer,seats.associateWith { Hand() })
    @Test fun kongPaymentsExcludeFormerWinner() {
        val ledger=play(won(0,1),Quad(0,Kong.HIDDEN),Quad(0,Kong.CLAIM,2),Quad(0,Kong.ADDED))
        assertEquals(listOf(7,1,-5,-3),seats.map(ledger::points))
    }
    @Test fun cappedSelfDrawAddsOnePerActiveOpponent() {
        val ledger=play(won(2,1),Win(null,mapOf(3 to Hand(Shape.PAIRS,true,roots=2))))
        assertEquals(listOf(-9,1,-10,18),seats.map(ledger::points)); assertEquals(1,ledger.nextDealer)
    }
    @Test fun firstSharedDiscardSelectsPayerAsDealer() {
        val ledger=play(won(3,0,1),won(null,2)); assertTrue(ledger.closed); assertEquals(3,ledger.nextDealer)
        assertEquals(listOf(1,1,2,-4),seats.map(ledger::points))
    }
    @Test fun robbedUpgradeHasNoKongIncome() {
        val ledger=play(Win(0,mapOf(2 to Hand()),Finish.ROB)); assertEquals(listOf(-2,0,2,0),seats.map(ledger::points))
        assertTrue(play(Quad(2,Kong.ADDED,waived=true)).payments.isEmpty())
    }
    @Test fun consecutiveKongIncomeIsSplitAndRoundedThenReversedForUnreadyOwner() {
        val chain=listOf(Quad(0,Kong.CLAIM,3),Quad(0,Kong.ADDED,chained=true),won(0,1,2).copy(finish=Finish.AFTER))
        val before=play(*chain.toTypedArray()); assertEquals(listOf(-5,4,4,-3),seats.map(before::points))
        val wall=Wall(mapOf(0 to Standing(Rest.NEVER),3 to Standing(Rest.READY,Hand(pure=true))))
        val after=play(*(chain+wall).toTypedArray()); assertEquals(listOf(-8,2,2,4),seats.map(after::points)); assertTrue(after.closed)
    }
    @Test fun threeWinsKeepLastPlayersKong() {
        val ledger=play(Quad(3,Kong.HIDDEN),won(3,0,1,2)); assertEquals(3,ledger.points(3))
    }
    @Test fun correctionsReplayFollowingHandsAndRejectConflictsAtomically() {
        val game=Game(rounds=listOf(listOf(Quad(3,Kong.CLAIM,0),won(0,1,2),won(0,3)),emptyList()))
        assertEquals(0,game.replay()[1].dealer)
        val fixed=game.edit(0,0,Quad(3,Kong.CLAIM,2)).edit(0,1,won(3,1,2))
        assertEquals(3,fixed.replay()[1].dealer); assertEquals(-1,fixed.replay()[0].points(2)); assertEquals(0,game.replay()[1].dealer)
        assertTrue(runCatching { game.edit(0,1,won(1,0)) }.isFailure)
    }
    @Test fun noWinnerKeepsDealerAndReadyHandsReceiveOnlyFromNonready() {
        val result=play(Wall(mapOf(0 to Standing(Rest.NOT_READY),1 to Standing(Rest.READY,Hand(Shape.TRIPLE)),2 to Standing(Rest.NEVER),3 to Standing(Rest.READY))))
        assertEquals(listOf(-3,4,-3,2),seats.map(result::points)); assertEquals(0,result.nextDealer)
    }
    @Test fun missingSuitViolationDeducts48WithoutCreditingOtherPlayers() {
        val wall = Wall(mapOf(
            0 to Standing(Rest.VIOLATION),
            1 to Standing(Rest.READY, Hand(Shape.TRIPLE)),
            2 to Standing(Rest.NEVER),
            3 to Standing(Rest.NOT_READY)
        ))
        val game = Game(rounds = listOf(listOf(wall)))
        val ledger = game.replay().single()
        assertEquals(listOf(-50, 6, -2, -2), seats.map(ledger::points))
        val deduction = ledger.payments.single { it.to == null }
        assertEquals(0, deduction.source)
        assertEquals(Message(R.string.missing_suit_penalty), deduction.reasons.single())

        val corrected = wall.copy(standing = wall.standing + (0 to Standing(Rest.NEVER)))
        val settled = game.edit(0, 0, corrected).replay().single()
        assertEquals(listOf(-2, 6, -2, -2), seats.map(settled::points))
    }
    @Test fun storedEventsRoundTripWithoutDuplicatingTransfers() {
        val game=Game(names=listOf("Änne","南","","Jo"),rounds=listOf(listOf(Quad(1,Kong.HIDDEN),won(2,3))))
        val restored=game.row("sample", 100).game(); assertEquals(game.copy(createdAt=100),restored); assertEquals(game.replay()[0].payments,restored.replay()[0].payments)
    }
    @Test fun oldSessionsKeepTheirDateWhenRenamed() {
        val legacy=SessionRow("sample", 100, "{}").game()
        assertEquals(defaultEmojis,legacy.emojis)
        val saved=legacy.copy(title="Freitag",emojis=listOf("🐲","🐯","🐼","🦊")).row("sample",200)
        assertEquals(200L,saved.touched)
        assertEquals(100L,saved.game().createdAt)
        assertEquals("Freitag",saved.game().title)
        assertEquals("🐲",saved.game().emojis.first())
    }
    @Test fun restartClearsCurrentRoundAndKeepsCompletedRoundAndDealer() {
        val game=Game(rounds=listOf(listOf(won(2,1,3,0)),listOf(Quad(2,Kong.HIDDEN),won(2,1))))
        val oldBook=game.replay()
        val restarted=game.restartRound().replay()
        assertEquals(oldBook.first().payments,restarted.first().payments)
        assertEquals(2,restarted.last().dealer)
        assertEquals(seats.toSet(),restarted.last().active)
        assertTrue(restarted.last().payments.isEmpty())
        assertFalse(restarted.last().closed)
    }
}
