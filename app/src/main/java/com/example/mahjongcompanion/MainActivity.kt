package com.example.mahjongcompanion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = Store.get(this).sessions()
        setContent {
            MaterialTheme(colorScheme = if(isSystemInDarkTheme()) darkColorScheme(primary=Color(0xFF92D6AF)) else lightColorScheme(primary=Color(0xFF196346), secondaryContainer=Color(0xFFDDEDE1), background=Color(0xFFF7F7F1))) { Mahjong(dao) }
        }
    }
}
@Composable fun CardBox(title: String, body: @Composable ColumnScope.()->Unit) {
    Surface(shape=RoundedCornerShape(18.dp),color=MaterialTheme.colorScheme.surfaceContainerLow,modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,style=MaterialTheme.typography.titleMedium); body() }
    }
}
@Composable fun Action(label: String, go: ()->Unit) { FilledTonalButton(go,Modifier.fillMaxWidth().heightIn(min=50.dp)) { Text(label) } }

enum class Screen(val label: Int) {
    HOME(R.string.home), NEW(R.string.new_session), HISTORY(R.string.history), TABLE(R.string.hand), ENTRY(R.string.entry),
    SCORES(R.string.scores), CELL(R.string.hand), SETTINGS(R.string.settings), PLAY_GUIDE(R.string.play_guide),
    SCORE_GUIDE(R.string.score_guide), TILES(R.string.tiles), GLOSSARY(R.string.glossary)
}
private val guides = listOf(Screen.PLAY_GUIDE, Screen.SCORE_GUIDE, Screen.TILES, Screen.GLOSSARY)
private enum class Confirmation { UNDO, RESTART }

@Composable private fun Mahjong(dao: SessionDao) {
    var rows by remember { mutableStateOf<List<SessionRow>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var id by rememberSaveable { mutableStateOf("") }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var seat by rememberSaveable { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(EntryMode.WIN) }
    var origin by rememberSaveable { mutableStateOf(Screen.TABLE) }
    var guideOrigin by rememberSaveable { mutableStateOf(Screen.HOME) }
    var scoreOrigin by rememberSaveable { mutableStateOf(Screen.TABLE) }
    var error by remember { mutableStateOf<Message?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirmation by rememberSaveable { mutableStateOf<Confirmation?>(null) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    suspend fun load() { try { rows=dao.list(); loaded=true } catch(ex: Exception) { error=Message(R.string.load_error) } }
    LaunchedEffect(dao) { load() }
    val row = rows.find { it.id == id }
    val game = remember(row) { row?.game() ?: Game() }
    val book = remember(game) { game.replay() }
    val current = book.last()
    fun back() {
        screen = when(screen) {
            Screen.ENTRY -> origin
            Screen.CELL -> Screen.SCORES
            Screen.SCORES -> scoreOrigin
            Screen.SETTINGS -> Screen.TABLE
            in guides -> guideOrigin
            else -> Screen.HOME
        }
    }
    BackHandler(screen != Screen.HOME && !drawer.isOpen) { if(!busy) back() }
    fun commit(candidate: Game, target: Screen, key: String = id) {
        if(busy) return
        busy=true
        scope.launch {
            try { val next=candidate.row(key); dao.save(next); rows=listOf(next)+rows.filterNot { it.id == key }; id=key; screen=target }
            catch(ex: Exception) { error=Message(R.string.save_error) }
            finally { busy=false }
        }
    }
    fun openEntry(hand: Int, pos: Int, type: EntryMode) { round=hand; index=pos; mode=type; origin=screen; screen=Screen.ENTRY }

    ModalNavigationDrawer(drawerState=drawer, gesturesEnabled=!busy && (drawer.isOpen || screen == Screen.HOME || screen == Screen.TABLE), drawerContent={
        ModalDrawerSheet {
            Text(tr(R.string.reference),Modifier.padding(20.dp),style=MaterialTheme.typography.titleMedium)
            guides.forEach { guide -> NavigationDrawerItem(label={Text(tr(guide.label))},selected=screen==guide,onClick={
                if(screen !in guides) guideOrigin=screen
                screen=guide
                scope.launch { drawer.close() }
            },modifier=Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)) }
        }
    }) {
        Surface(color=MaterialTheme.colorScheme.background,modifier=Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().imePadding().fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                    IconButton({ scope.launch { drawer.open() } },enabled=!busy) { Icon(painterResource(R.drawable.ic_menu),tr(R.string.menu)) }
                    Text(tr(R.string.brand),style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary,modifier=Modifier.weight(1f))
                    if(screen != Screen.HOME) TextButton({ back() },enabled=!busy) { Text(tr(R.string.back)) }
                }
                if(screen == Screen.TABLE && row != null) {
                    Row(Modifier.fillMaxWidth().padding(start=20.dp,end=12.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(game.sessionTitle(),Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                        IconButton({ scoreOrigin=Screen.TABLE; screen=Screen.SCORES },enabled=!busy) { Icon(painterResource(R.drawable.ic_scores),tr(R.string.scores)) }
                        IconButton({ screen=Screen.SETTINGS },enabled=!busy) { Icon(painterResource(R.drawable.ic_settings),tr(R.string.session_settings)) }
                    }
                }
                key(screen,id) { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(when(screen) {
                        Screen.TABLE -> tr(R.string.hand_number,book.size)
                        Screen.ENTRY -> tr(mode.label)
                        Screen.CELL -> tr(R.string.hand_player,round+1,game.player(seat))
                        else -> tr(screen.label)
                    },style=if(screen==Screen.TABLE) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineMedium)
                    val issue=error
                    when {
                        issue != null -> { Text(issue.localized()); Action(tr(R.string.retry)) { error=null; if(!loaded) scope.launch { load() } } }
                        !loaded || busy -> CircularProgressIndicator()
                        screen == Screen.HOME -> {
                            Text(tr(R.string.tagline),style=MaterialTheme.typography.bodyMedium)
                            Button({ screen=Screen.NEW },Modifier.fillMaxWidth()) { Text(tr(R.string.new_session_button)) }
                            rows.firstOrNull()?.let { recent -> val record=remember(recent){recent.game()}; Action(tr(R.string.resume_session,record.sessionTitle())) { id=recent.id; screen=Screen.TABLE } }
                            if(rows.isNotEmpty()) Action(tr(R.string.history_count,rows.size)) { screen=Screen.HISTORY }
                        }
                        screen == Screen.HISTORY -> rows.forEach { saved ->
                            val record=remember(saved){saved.game()}
                            CardBox(record.sessionTitle()) {
                                Text(dateOnly(record.createdAt)); Text(seats.map { record.player(it) }.joinToString(tr(R.string.separator)))
                                Action(tr(R.string.resume)) { id=saved.id; screen=Screen.TABLE }
                                TextButton({ id=saved.id; scoreOrigin=Screen.HISTORY; screen=Screen.SCORES }) { Text(tr(R.string.view_scores)) }
                            }
                        }
                        screen == Screen.NEW || screen == Screen.SETTINGS -> {
                            val fresh=screen == Screen.NEW
                            val history=remember(rows) { rows.flatMap { saved -> val record=saved.game(); seats.map { PlayerSuggestion(record.names[it],record.emojis[it]) } }.filter { it.name.isNotBlank() }.distinctBy { it.name } }
                            Settings(if(fresh) Game() else game,history) { commit(it,Screen.TABLE,if(fresh) UUID.randomUUID().toString() else id) }
                        }
                        screen == Screen.TABLE -> {
                            RoundScores(game,current)
                            if(current.closed) {
                                Text(tr(R.string.hand_settled)); Action(tr(R.string.next_hand,game.player(current.nextDealer))) { commit(game.copy(rounds=game.rounds+listOf(emptyList<Event>())),Screen.TABLE) }
                            } else EntryMode.entries.forEach { type -> Action(tr(type.label)) { openEntry(book.lastIndex,game.rounds.last().size,type) } }
                            TextButton({ confirmation=Confirmation.UNDO },enabled=game.rounds.last().isNotEmpty()) { Text(tr(R.string.undo)) }
                            TextButton({ confirmation=Confirmation.RESTART },enabled=game.rounds.last().isNotEmpty()) { Text(tr(R.string.restart),color=if(game.rounds.last().isNotEmpty()) MaterialTheme.colorScheme.error else LocalContentColor.current) }
                        }
                        screen == Screen.ENTRY -> Entry(game,round,index,mode,busy) { candidate ->
                            val closed = candidate.replay().last().closed
                            if(origin != Screen.CELL && closed) scoreOrigin=Screen.TABLE
                            commit(candidate,if(origin==Screen.CELL) Screen.CELL else if(closed) Screen.SCORES else Screen.TABLE)
                        }
                        screen == Screen.SCORES -> ScoreTable(game,book) { hand,player -> round=hand; seat=player; screen=Screen.CELL }
                        screen == Screen.CELL -> {
                            val ledger=book[round]; Text(tr(R.string.balance,signed(ledger.points(seat))))
                            game.rounds[round].forEachIndexed { pos,event ->
                                val items=ledger.payments.filter { it.source==pos && it.delta(seat)!=0 }
                                CardBox(tr(R.string.event_number,pos+1,tr(event.label()))) {
                                    if(items.isEmpty()) Text(tr(R.string.no_seat_payment))
                                    items.forEach { item ->
                                        val recipient = item.to
                                        Text(if (recipient == null) {
                                            tr(R.string.deduction_details, game.player(item.from), signed(-item.amount), item.reason())
                                        } else {
                                            tr(R.string.payment_details, game.player(item.from), game.player(recipient), item.amount, item.reason())
                                        })
                                    }
                                    TextButton({ openEntry(round,pos,event.entryMode()) }) { Text(tr(R.string.correct_entry)) }
                                }
                            }
                        }
                        else -> Guide(screen)
                    }
                    Spacer(Modifier.height(20.dp))
                } }
            }
        }
    }
    confirmation?.let { choice ->
        val restart = choice == Confirmation.RESTART
        AlertDialog(onDismissRequest={confirmation=null},title={Text(tr(if(restart) R.string.restart_title else R.string.undo_title))},
            text={Text(tr(if(restart) R.string.restart_message else R.string.undo_message))},
            confirmButton={TextButton({
                confirmation=null
                val changed = if(restart) game.restartRound() else game.copy(rounds=game.rounds.dropLast(1)+listOf(game.rounds.last().dropLast(1)))
                commit(changed,Screen.TABLE)
            }) { Text(tr(if(restart) R.string.restart else R.string.undo_confirm)) }},
            dismissButton={TextButton({ confirmation=null }) { Text(tr(R.string.cancel)) }})
    }
}
