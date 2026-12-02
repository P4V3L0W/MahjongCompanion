package com.example.mahjongcompanion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable fun CardBox(title: String, body: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(title, style = MaterialTheme.typography.titleMedium); body() }
    }
}
@Composable fun Action(label: String, go: () -> Unit) { FilledTonalButton(go, Modifier.fillMaxWidth().heightIn(min = 50.dp)) { Text(label) } }

@Composable fun MahjongApp(model: MahjongViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val nav = state.nav
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(nav.screen != Screen.HOME && !drawer.isOpen) { model.back() }
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = !state.busy && (drawer.isOpen || nav.screen == Screen.HOME || nav.screen == Screen.TABLE),
        drawerContent = {
            GuideDrawer(nav.screen) { guide -> model.openGuide(guide); scope.launch { drawer.close() } }
        }
    ) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().fillMaxSize()) {
                TopBar(nav.screen != Screen.HOME, state.busy, { scope.launch { drawer.open() } }, model::back)
                if (nav.screen == Screen.TABLE && state.selected != null) {
                    SessionBar(state.game, state.busy, model::showScores) { model.show(Screen.SETTINGS) }
                }
                key(nav.screen, nav.id) {
                    Column(
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Heading(state)
                        ScreenContent(state, model)
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }
    nav.confirmation?.let { ConfirmationDialog(it, model::confirm, model::dismiss) }
}

@Composable private fun GuideDrawer(screen: Screen, open: (Screen) -> Unit) = ModalDrawerSheet {
    Text(tr(R.string.reference), Modifier.padding(20.dp), style = MaterialTheme.typography.titleMedium)
    guides.forEach { guide ->
        NavigationDrawerItem(
            label = { Text(tr(guide.label)) },
            selected = screen == guide,
            onClick = { open(guide) },
            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
        )
    }
}

@Composable private fun TopBar(showBack: Boolean, busy: Boolean, menu: () -> Unit, back: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(menu, enabled = !busy) { Icon(painterResource(R.drawable.ic_menu), tr(R.string.menu)) }
        Text(tr(R.string.brand), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        if (showBack) TextButton(back, enabled = !busy) { Text(tr(R.string.back)) }
    }
}

@Composable private fun SessionBar(game: Game, busy: Boolean, scores: () -> Unit, settings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(game.sessionTitle(), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        IconButton(scores, enabled = !busy) { Icon(painterResource(R.drawable.ic_scores), tr(R.string.scores)) }
        IconButton(settings, enabled = !busy) { Icon(painterResource(R.drawable.ic_settings), tr(R.string.session_settings)) }
    }
}

@Composable private fun Heading(state: UiState) {
    val nav = state.nav
    Text(
        when (nav.screen) {
            Screen.TABLE -> tr(R.string.hand_number, state.book.size)
            Screen.ENTRY -> tr(nav.mode.label)
            Screen.CELL -> tr(R.string.hand_player, nav.round + 1, state.game.player(nav.seat))
            else -> tr(nav.screen.label)
        },
        style = if (nav.screen == Screen.TABLE) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium
    )
}

@Composable private fun ScreenContent(state: UiState, model: MahjongViewModel) {
    val nav = state.nav
    val issue = state.error
    when {
        issue != null -> { Text(issue.localized()); Action(tr(R.string.retry), model::retry) }
        !state.loaded || state.busy -> CircularProgressIndicator()
        else -> when (nav.screen) {
            Screen.HOME -> HomeScreen(state.recent, state.sessions.size, { model.show(Screen.NEW) }, { model.open(it) }) { model.show(Screen.HISTORY) }
            Screen.HISTORY -> HistoryScreen(state.sessions, model::open, model::askDelete)
            Screen.NEW, Screen.SETTINGS -> Settings(if (nav.screen == Screen.NEW) Game() else state.game, state.suggestions, model::saveSettings)
            Screen.TABLE -> TableScreen(state.game, state.book, model::openEntry, model::nextHand, model::ask)
            Screen.ENTRY -> Entry(state.game, nav.round, nav.index, nav.mode, model::submitEntry)
            Screen.SCORES -> ScoreTable(state.game, state.book, model::inspect)
            Screen.CELL -> CellScreen(state.game, state.book, nav.round, nav.seat) { pos, mode -> model.openEntry(nav.round, pos, mode) }
            else -> Guide(nav.screen)
        }
    }
}

@Composable private fun HomeScreen(recent: SessionRecord.Valid?, count: Int, create: () -> Unit, resume: (String) -> Unit, history: () -> Unit) {
    Text(tr(R.string.tagline), style = MaterialTheme.typography.bodyMedium)
    Button(create, Modifier.fillMaxWidth()) { Text(tr(R.string.new_session_button)) }
    recent?.let { Action(tr(R.string.resume_session, it.game.sessionTitle())) { resume(it.id) } }
    if (count > 0) Action(tr(R.string.history_count, count), history)
}

@Composable private fun HistoryScreen(sessions: List<SessionRecord>, open: (String, Screen) -> Unit, delete: (String) -> Unit) {
    sessions.forEach { record ->
        if (record is SessionRecord.Damaged) CardBox(tr(R.string.damaged_session)) {
            Text(dateOnly(record.touched))
            Text(tr(R.string.damaged_session_help), style = MaterialTheme.typography.bodySmall)
            TextButton({ delete(record.id) }) { Text(tr(R.string.delete_session), color = MaterialTheme.colorScheme.error) }
        } else if (record is SessionRecord.Valid) CardBox(record.game.sessionTitle()) {
            Text(dateOnly(record.game.createdAt))
            Text(seats.map { record.game.player(it) }.joinToString(tr(R.string.separator)))
            Action(tr(R.string.resume)) { open(record.id, Screen.TABLE) }
            TextButton({ open(record.id, Screen.SCORES) }) { Text(tr(R.string.view_scores)) }
        }
    }
}

@Composable private fun TableScreen(game: Game, book: List<Ledger>, openEntry: (Int, Int, EntryMode) -> Unit, nextHand: () -> Unit, ask: (Confirmation) -> Unit) {
    val current = book.last()
    RoundScores(game, current)
    if (current.closed) {
        Text(tr(R.string.hand_settled))
        Action(tr(R.string.next_hand, game.player(current.nextDealer)), nextHand)
    } else {
        EntryMode.entries.forEach { type -> Action(tr(type.label)) { openEntry(book.lastIndex, game.rounds.last().size, type) } }
    }
    val editable = game.rounds.last().isNotEmpty()
    TextButton({ ask(Confirmation.UNDO) }, enabled = editable) { Text(tr(R.string.undo)) }
    TextButton({ ask(Confirmation.RESTART) }, enabled = editable) {
        Text(tr(R.string.restart), color = if (editable) MaterialTheme.colorScheme.error else LocalContentColor.current)
    }
}

@Composable private fun CellScreen(game: Game, book: List<Ledger>, round: Int, seat: Int, correct: (Int, EntryMode) -> Unit) {
    val ledger = book[round]
    Text(tr(R.string.balance, signed(ledger.points(seat))))
    game.rounds[round].forEachIndexed { pos, event ->
        val items = ledger.payments.filter { it.source == pos && it.delta(seat) != 0 }
        CardBox(tr(R.string.event_number, pos + 1, tr(event.label()))) {
            if (items.isEmpty()) Text(tr(R.string.no_seat_payment))
            items.forEach { item ->
                val recipient = item.to
                Text(
                    if (recipient == null) tr(R.string.deduction_details, game.player(item.from), signed(-item.amount), item.reason())
                    else tr(R.string.payment_details, game.player(item.from), game.player(recipient), item.amount, item.reason())
                )
            }
            TextButton({ correct(pos, event.entryMode()) }) { Text(tr(R.string.correct_entry)) }
        }
    }
}

@Composable private fun ConfirmationDialog(choice: Confirmation, confirm: () -> Unit, dismiss: () -> Unit) {
    val (title, message, action) = when (choice) {
        Confirmation.UNDO -> Triple(R.string.undo_title, R.string.undo_message, R.string.undo_confirm)
        Confirmation.RESTART -> Triple(R.string.restart_title, R.string.restart_message, R.string.restart)
        Confirmation.DELETE -> Triple(R.string.delete_title, R.string.delete_message, R.string.delete_confirm)
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(tr(title)) },
        text = { Text(tr(message)) },
        confirmButton = { TextButton(confirm) { Text(tr(action)) } },
        dismissButton = { TextButton(dismiss) { Text(tr(R.string.cancel)) } }
    )
}
