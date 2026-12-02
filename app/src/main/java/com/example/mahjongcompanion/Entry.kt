package com.example.mahjongcompanion

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Choices(title: String, options: List<String>, selected: Set<Int>, choose: (Int) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { index, text ->
            FilterChip(
                index in selected,
                { choose(index) },
                { Text(text) })
        }
    }
}

@Composable
private fun EntryGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
private fun DescribeHand(hand: Hand, change: (Hand) -> Unit) = EntryGroup {
    Choices(
        tr(R.string.hand_shape),
        Shape.entries.map { tr(it.label) },
        setOf(hand.shape.ordinal)
    ) {
        val shape = Shape.entries[it]; change(
        hand.copy(
            shape = shape,
            hook = hand.hook && shape != Shape.PAIRS
        )
    )
    }
    Choices(
        tr(R.string.features),
        listOf(tr(R.string.pure)) + if (hand.shape == Shape.PAIRS) emptyList() else listOf(tr(R.string.hook)),
        buildSet { if (hand.pure) add(0); if (hand.hook) add(1) }) {
        change(if (it == 0) hand.copy(pure = !hand.pure) else hand.copy(hook = !hand.hook))
    }
    Choices(tr(R.string.roots), (0..4).map(Int::toString), setOf(hand.roots)) {
        change(
            hand.copy(
                roots = it
            )
        )
    }
}

@Composable
fun Entry(game: Game, round: Int, index: Int, mode: EntryMode, busy: Boolean, save: (Game) -> Unit) {
    val context = LocalContext.current
    val events = game.rounds[round]
    val original = events.getOrNull(index)
    val prior = remember(
        game,
        round,
        index
    ) {
        Ledger(game.replay()[round].dealer).apply {
            events.take(index).forEachIndexed(::applyEvent)
        }
    }
    val active = prior.active.toList()
    val quad = original as? Quad
    val win = original as? Win
    var owner by remember { mutableStateOf(quad?.owner ?: win?.payer ?: -1) }
    var kong by remember {
        mutableStateOf(
            quad?.kind ?: Kong.ADDED.takeIf { win?.finish == Finish.ROB })
    }
    var payer by remember { mutableIntStateOf(quad?.payer ?: -1) }
    var waived by remember { mutableStateOf(quad?.waived ?: false) }
    var chained by remember { mutableStateOf(quad?.chained ?: false) }
    var robbed by remember { mutableStateOf<Boolean?>(if (original == null) null else win?.finish == Finish.ROB) }
    var self by remember { mutableStateOf<Boolean?>(win?.let { it.payer == null }) }
    var winners by remember { mutableStateOf(win?.winners ?: emptyMap()) }
    var finish by remember { mutableStateOf(win?.finish ?: Finish.NORMAL) }
    var lastTile by remember { mutableStateOf(win?.lastTile ?: false) }
    var rest by remember { mutableStateOf((original as? Wall)?.standing ?: emptyMap()) }
    var error by remember { mutableStateOf("") }
    val names = seats.map { game.player(it) }
    fun players(list: List<Int>) = list.map { names[it] }
    val robbery = mode == EntryMode.KONG && kong == Kong.ADDED && robbed == true
    val selfDraw = mode == EntryMode.WIN && self == true
    if (mode == EntryMode.KONG) {
        Choices(
            tr(R.string.kong_owner),
            players(active),
            setOf(active.indexOf(owner))
        ) { owner = active[it]; payer = -1; winners = emptyMap(); chained = false }
        if (owner >= 0) EntryGroup { Choices(
            tr(R.string.kong_type),
            Kong.entries.map { tr(it.label) },
            setOf(kong?.ordinal ?: -1)
        ) { kong = Kong.entries[it]; robbed = null; waived = false; winners = emptyMap() } }
        if (kong == Kong.CLAIM) EntryGroup {
            val others = active - owner
            Choices(
                tr(R.string.kong_payer),
                players(others),
                setOf(others.indexOf(payer))
            ) { payer = others[it] }
        }
        if (kong == Kong.ADDED) EntryGroup {
            Choices(
                tr(R.string.rob_question),
                listOf(tr(R.string.no), tr(R.string.rob_yes)),
                if (robbed == null) emptySet() else setOf(if (robbed == true) 1 else 0)
            ) { robbed = it == 1 }
            if (robbed == false) Choices(
                tr(R.string.waiver_question),
                listOf(tr(R.string.no), tr(R.string.yes)),
                setOf(if (waived) 1 else 0)
            ) { waived = it == 1 }
        }
        if (prior.previousKong == owner && !robbery) Choices(
            tr(R.string.chain_question),
            listOf(tr(R.string.no), tr(R.string.yes)),
            setOf(if (chained) 1 else 0)
        ) { chained = it == 1 }
    }
    if (mode == EntryMode.WIN) {
        Choices(
            tr(R.string.how_won),
            listOf(tr(R.string.self_draw), tr(R.string.discard)),
            if (self == null) emptySet() else setOf(if (selfDraw) 0 else 1)
        ) { self = it == 0; owner = -1; winners = emptyMap(); finish = Finish.NORMAL }
        if (self == false) EntryGroup { Choices(
            tr(R.string.who_discarded),
            players(active),
            setOf(active.indexOf(owner))
        ) { owner = active[it]; winners = winners - owner; finish = Finish.NORMAL } }
    }
    if (robbery || mode == EntryMode.WIN && (selfDraw || self == false && owner >= 0)) {
        val eligible = if (selfDraw) active else active - owner
        Choices(
            if (selfDraw) tr(R.string.who_won) else tr(R.string.all_winners),
            players(eligible),
            eligible.indices.filter { eligible[it] in winners }.toSet()
        ) { pos ->
            val seat = eligible[pos]; winners =
            if (seat in winners) winners - seat else (if (selfDraw) emptyMap() else winners) + (seat to Hand()); finish =
            Finish.NORMAL
        }
        for (seat in winners.keys.sorted()) {
            val hand = winners.getValue(seat)
            val fan = hand.fan(winBonusFan(if (robbery) Finish.ROB else finish, lastTile))
            CardBox(tr(R.string.hand_fan_title, names[seat], fan)) {
                DescribeHand(hand) {
                    winners = winners + (seat to it)
                }
            }
        }
        val special = when {
            selfDraw && prior.previousKong in winners -> Finish.REPLACEMENT; !selfDraw && !robbery && prior.previousKong == owner -> Finish.AFTER; else -> null
        }
        if (special != null) Choices(
            tr(R.string.timing),
            listOf(tr(R.string.normal), tr(special.label)),
            setOf(if (finish == special) 1 else 0)
        ) { finish = if (it == 1) special else Finish.NORMAL }
        Choices(
            tr(R.string.last_tile_question),
            listOf(tr(R.string.no), tr(R.string.yes)),
            setOf(if (lastTile) 1 else 0)
        ) { lastTile = it == 1 }
    }
    if (mode == EntryMode.WALL) {
        Text(tr(R.string.wall_prompt))
        for (seat in active) CardBox(names[seat]) {
            val standing = rest[seat]
            Choices(
                tr(R.string.standing),
                Rest.entries.map { tr(it.label) },
                setOf(standing?.state?.ordinal ?: -1)
            ) { rest = rest + (seat to Standing(Rest.entries[it], standing?.hand ?: Hand())) }
            if (standing?.state == Rest.READY) {
                Text(tr(R.string.best_hand, standing.hand.fan()))
                DescribeHand(standing.hand) {
                    rest = rest + (seat to standing.copy(hand = it))
                }
            }
            when (standing?.state) {
                Rest.NEVER -> Text(tr(R.string.never_cleared_help))
                Rest.VIOLATION -> Text(tr(R.string.violation_help, MISSING_SUIT_PENALTY))
                else -> Unit
            }
        }
    }
    val draft = when {
        mode == EntryMode.WALL && rest.keys == prior.active -> Wall(rest)
        (mode == EntryMode.WIN || robbery) && winners.isNotEmpty() && (selfDraw || owner >= 0) -> Win(
            if (selfDraw) null else owner,
            winners,
            if (robbery) Finish.ROB else finish,
            lastTile
        )

        mode == EntryMode.KONG && owner >= 0 && kong != null && (kong != Kong.ADDED || robbed == false) && (kong != Kong.CLAIM || payer >= 0) -> Quad(
            owner,
            kong!!,
            payer.takeIf { kong == Kong.CLAIM },
            waived,
            chained
        )

        else -> null
    }
    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    Button({
        val event = draft ?: return@Button
        val candidate = try {
            game.edit(round, index, event)
        } catch (failure: RuleIssue) {
            error = context.localize(failure.text)
            return@Button
        }
        error = ""
        save(candidate)
    }, enabled = draft != null && !busy) { Text(tr(R.string.book)) }
}
