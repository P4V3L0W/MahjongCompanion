package com.example.mahjongcompanion

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

val seats = (0..3).toList()
val winds = listOf(R.string.east, R.string.south, R.string.west, R.string.north)
val defaultEmojis = listOf("🐉", "🐯", "🐼", "🦊")
enum class Shape(val label: Int, val fan: Int) { BASIC(R.string.basic,0), TRIPLE(R.string.triples,1), PAIRS(R.string.pairs,2) }
enum class Kong(val label: Int, val price: Int) { HIDDEN(R.string.kong_hidden,2), CLAIM(R.string.kong_claim,2), ADDED(R.string.kong_added,1) }
enum class Finish(val label: Int) { NORMAL(R.string.normal), REPLACEMENT(R.string.replacement), AFTER(R.string.after_kong), ROB(R.string.rob) }
fun winBonusFan(finish: Finish, lastTile: Boolean) =
    (if (finish == Finish.NORMAL) 0 else 1) + (if (lastTile) 1 else 0)
const val MISSING_SUIT_PENALTY = 48
enum class Rest(val label: Int) { NOT_READY(R.string.not_ready), READY(R.string.ready), NEVER(R.string.never_cleared), VIOLATION(R.string.violation) }
@Serializable data class Hand(val shape: Shape = Shape.BASIC, val pure: Boolean = false, val hook: Boolean = false, val roots: Int = 0) {
    fun fan(extra: Int = 0): Int {
        requireRule(roots in 0..4 && !(hook && shape == Shape.PAIRS), R.string.invalid_hand)
        return shape.fan + (if (pure) 2 else 0) + (if (hook) 1 else 0) + roots + extra
    }
    fun value(extra: Int = 0) = 1 shl fan(extra).coerceAtMost(3)
    fun description() = listOfNotNull(Message(shape.label), Message(R.string.pure).takeIf { pure }, Message(R.string.hook).takeIf { hook }, Message.plural(R.plurals.root_count, roots, roots).takeIf { roots > 0 })
}
@Serializable data class Standing(val state: Rest, val hand: Hand = Hand())
@Serializable sealed interface Event
// Serial names are persisted in saved sessions; never change them.
@Serializable @SerialName("com.example.mahjongcompanion.Quad") data class Quad(val owner: Int, val kind: Kong, val payer: Int? = null, val waived: Boolean = false, val chained: Boolean = false): Event
@Serializable @SerialName("com.example.mahjongcompanion.Win") data class Win(val payer: Int?, val winners: Map<Int, Hand>, val finish: Finish = Finish.NORMAL, val lastTile: Boolean = false): Event
@Serializable @SerialName("com.example.mahjongcompanion.Wall") data class Wall(val standing: Map<Int, Standing>): Event
@Serializable data class Game(val names: List<String> = List(4){""}, val currency: String = "", val rate: String = "", val rounds: List<List<Event>> = listOf(emptyList()), val title: String = "", val emojis: List<String> = defaultEmojis, val createdAt: Long = 0) {
    fun restartRound() = copy(rounds = rounds.dropLast(1) + listOf(emptyList()))
    fun edit(round: Int, index: Int, event: Event): Game {
        val changed = rounds.mapIndexed { number, events -> if (number != round) events else events.toMutableList().apply { if (index == size) add(event) else set(index,event) } }
        return copy(rounds = changed).also { it.replay() }
    }
    fun replay(): List<Ledger> {
        var dealer = 0
        return rounds.mapIndexed { number, events ->
            val ledger = Ledger(dealer)
            events.forEachIndexed { index, event -> try { ledger.applyEvent(index,event) } catch (issue: RuleIssue) { throw RuleIssue(Message(R.string.entry_issue, number+1, index+1, issue.text)) } }
            requireRule(number == rounds.lastIndex || ledger.closed, R.string.round_not_closed, number+1)
            dealer = ledger.nextDealer
            ledger
        }
    }
}
data class Message(val resource: Int, val args: List<Any>, val quantity: Int?) {
    constructor(resource: Int, vararg args: Any) : this(resource, args.toList(), null)
    companion object {
        fun plural(resource: Int, quantity: Int, vararg args: Any) = Message(resource, args.toList(), quantity = quantity)
    }
}
class RuleIssue(val text: Message) : IllegalArgumentException()
private fun requireRule(condition: Boolean, resource: Int, vararg args: Any) {
    if (!condition) throw RuleIssue(Message(resource, *args))
}
data class Payment(val source: Int, val from: Int, val to: Int?, val amount: Int, val reasons: List<Message>) {
    fun delta(seat: Int) = when(seat){ from -> -amount; to -> amount; else -> 0 }
}
class Ledger(val dealer: Int) {
    val active = seats.toMutableSet()
    val payments = mutableListOf<Payment>()
    var closed = false; private set
    var nextDealer = dealer; private set
    var previousKong: Int? = null; private set
    private val earnings = mutableListOf<Payment>()
    private val transfers = mutableListOf<Payment>()
    private var chain = 0
    fun points(seat: Int) = payments.sumOf { it.delta(seat) }
    fun applyEvent(index: Int, event: Event) {
        requireRule(!closed, R.string.round_closed)
        fun checkSeat(seat: Int) = requireRule(seat in active, R.string.seat_inactive, Message(winds.getOrNull(seat) ?: R.string.unknown_seat))
        fun book(from: Int, to: Int?, amount: Int, vararg reasons: Message) = Payment(index,from,to,amount,reasons.toList()).also { payments.add(it) }
        when(event) {
            is Quad -> {
                checkSeat(event.owner)
                requireRule(!event.chained || previousKong == event.owner, R.string.invalid_chain)
                requireRule(!event.waived || event.kind == Kong.ADDED, R.string.invalid_waiver)
                val payers = if(event.kind == Kong.CLAIM) listOf(event.payer ?: throw RuleIssue(Message(R.string.payer_missing))) else active.filter { it != event.owner }
                if (!event.chained) chain = 0
                for (payer in payers) {
                    checkSeat(payer); requireRule(payer != event.owner, R.string.own_discard)
                    if (!event.waived) { earnings += book(payer,event.owner,event.kind.price,Message(event.kind.label)); chain += event.kind.price }
                }
                previousKong = event.owner
            }
            is Win -> {
                requireRule(event.winners.isNotEmpty(), R.string.winner_missing)
                event.payer?.let { checkSeat(it) }; event.winners.keys.forEach(::checkSeat)
                requireRule(event.payer !in event.winners.keys && (event.payer != null || event.winners.size == 1), R.string.invalid_winners)
                when(event.finish) {
                    Finish.REPLACEMENT -> requireRule(event.payer == null && previousKong in event.winners.keys, R.string.invalid_replacement)
                    Finish.AFTER -> requireRule(event.payer != null && previousKong == event.payer, R.string.invalid_after_kong)
                    Finish.ROB -> requireRule(event.payer != null, R.string.rob_payer_missing)
                    Finish.NORMAL -> Unit
                }
                for ((winner, hand) in event.winners) {
                    val self = event.payer == null
                    val value = hand.value(winBonusFan(event.finish, event.lastTile)) + if(self) 1 else 0
                    val reasons = listOfNotNull(Message(if(self) R.string.self_draw_bonus else R.string.hu), Message(event.finish.label).takeUnless { event.finish == Finish.NORMAL }, Message(R.string.last_tile).takeIf { event.lastTile }) + hand.description()
                    (event.payer?.let(::listOf) ?: active.filter { it != winner }).forEach { book(it,winner,value,*reasons.toTypedArray()) }
                    if(event.finish == Finish.AFTER && chain > 0) transfers += book(event.payer!!,winner,(chain+event.winners.size-1)/event.winners.size,Message(R.string.kong_transfer))
                }
                if(active.size == 4) nextDealer = event.winners.keys.singleOrNull() ?: event.payer!!
                active.removeAll(event.winners.keys); closed = active.size == 1
                previousKong = null; chain = 0
            }
            is Wall -> {
                requireRule(event.standing.keys == active, R.string.invalid_standing)
                val ready = event.standing.filterValues { it.state == Rest.READY }
                for (seat in active - ready.keys) {
                    if (event.standing.getValue(seat).state == Rest.VIOLATION) {
                        book(seat, null, MISSING_SUIT_PENALTY, Message(R.string.missing_suit_penalty))
                    }
                    earnings.filter { it.to == seat }.forEach { book(seat,it.from,it.amount,Message(R.string.kong_refund)) }
                    transfers.filter { it.from == seat }.forEach { book(checkNotNull(it.to),seat,it.amount,Message(R.string.kong_transfer_refund)) }
                    ready.forEach { (recipient, standing) -> book(seat,recipient,standing.hand.value(),Message(R.string.listening_hand),*standing.hand.description().toTypedArray()) }
                }
                closed = true
            }
        }
    }
}
