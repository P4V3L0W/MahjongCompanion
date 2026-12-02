package com.example.mahjongcompanion

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class UiState(
    val sessions: List<SessionRecord> = emptyList(),
    val suggestions: List<PlayerSuggestion> = emptyList(),
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val error: Message? = null,
    val nav: Nav = Nav()
) {
    val selected get() = sessions.firstOrNull { it.id == nav.id } as? SessionRecord.Valid
    val game get() = selected?.game ?: blank.game
    val book get() = selected?.book ?: blank.book
    val recent get() = sessions.firstOrNull { it is SessionRecord.Valid } as? SessionRecord.Valid

    private companion object {
        val blank = Game().let { SessionRecord.Valid("", 0, it, it.replay()) }
    }
}

class MahjongViewModel(private val repo: SessionRepository, private val handle: SavedStateHandle) : ViewModel() {
    private val mutableState = MutableStateFlow(UiState(nav = handle[NAV] ?: Nav()))
    val state: StateFlow<UiState> = mutableState.asStateFlow()

    init { load() }

    private fun update(change: (UiState) -> UiState) {
        mutableState.update(change)
        handle[NAV] = mutableState.value.nav
    }
    private fun navigate(change: Nav.() -> Nav) = update { it.copy(nav = it.nav.change()) }

    private fun load() {
        viewModelScope.launch {
            try {
                val sessions = repo.list()
                update { it.withSessions(sessions).copy(loaded = true).ensureSelection() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                update { it.copy(error = Message(R.string.load_error)) }
            }
        }
    }

    fun retry() {
        val reload = !state.value.loaded
        update { it.copy(error = null) }
        if (reload) load()
    }

    fun show(screen: Screen) = navigate { copy(screen = screen) }
    fun showScores() = navigate { copy(scoreOrigin = screen, screen = Screen.SCORES) }
    fun openGuide(guide: Screen) = navigate { copy(guideOrigin = if (screen in guides) guideOrigin else screen, screen = guide) }
    fun back() { if (!state.value.busy) navigate { back() } }
    fun open(id: String, screen: Screen = Screen.TABLE) = update {
        it.copy(nav = it.nav.copy(id = id, screen = screen, scoreOrigin = if (screen == Screen.SCORES) it.nav.screen else it.nav.scoreOrigin)).ensureSelection()
    }
    fun inspect(round: Int, seat: Int) = navigate { copy(round = round, seat = seat, screen = Screen.CELL) }
    fun openEntry(round: Int, index: Int, mode: EntryMode) = navigate { copy(round = round, index = index, mode = mode, origin = screen, screen = Screen.ENTRY) }
    fun ask(choice: Confirmation) = navigate { copy(confirmation = choice) }
    fun askDelete(id: String) = navigate { copy(confirmation = Confirmation.DELETE, pendingDelete = id) }
    fun dismiss() = navigate { copy(confirmation = null, pendingDelete = "") }

    fun saveSettings(game: Game) {
        val nav = state.value.nav
        commit(game, Screen.TABLE, if (nav.screen == Screen.NEW) UUID.randomUUID().toString() else nav.id)
    }

    fun submitEntry(candidate: Game) {
        val fromCell = state.value.nav.origin == Screen.CELL
        val closed = candidate.replay().last().closed
        if (!fromCell && closed) navigate { copy(scoreOrigin = Screen.TABLE) }
        commit(candidate, if (fromCell) Screen.CELL else if (closed) Screen.SCORES else Screen.TABLE)
    }

    fun nextHand() {
        val game = state.value.game
        commit(game.copy(rounds = game.rounds + listOf(emptyList())), Screen.TABLE)
    }

    fun confirm() {
        val current = state.value
        val choice = current.nav.confirmation ?: return
        dismiss()
        val game = current.game
        when (choice) {
            Confirmation.UNDO -> commit(game.copy(rounds = game.rounds.dropLast(1) + listOf(game.rounds.last().dropLast(1))), Screen.TABLE)
            Confirmation.RESTART -> commit(game.restartRound(), Screen.TABLE)
            Confirmation.DELETE -> delete(current.nav.pendingDelete)
        }
    }

    private fun delete(id: String) {
        if (state.value.busy || id.isEmpty()) return
        update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                repo.delete(id)
                update { s -> s.withSessions(s.sessions.filterNot { it.id == id }).ensureSelection() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                update { it.copy(error = Message(R.string.delete_error)) }
            } finally {
                update { it.copy(busy = false) }
            }
        }
    }

    private fun commit(candidate: Game, target: Screen, key: String = state.value.nav.id) {
        if (state.value.busy) return
        update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                val saved = repo.save(key, candidate)
                update { s -> s.withSessions(listOf(saved) + s.sessions.filterNot { it.id == key }).copy(nav = s.nav.copy(id = key, screen = target)) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                update { it.copy(error = Message(R.string.save_error)) }
            } finally {
                update { it.copy(busy = false) }
            }
        }
    }

    private fun UiState.withSessions(sessions: List<SessionRecord>) = copy(
        sessions = sessions,
        suggestions = sessions.filterIsInstance<SessionRecord.Valid>()
            .flatMap { record -> seats.map { PlayerSuggestion(record.game.names[it], record.game.emojis[it]) } }
            .filter { it.name.isNotBlank() }.distinctBy { it.name }
    )

    /** Leaves session screens when the selected session is missing or damaged. */
    private fun UiState.ensureSelection() =
        if (!loaded || nav.screen !in sessionScreens || selected != null) this
        else copy(nav = nav.copy(screen = Screen.HOME, confirmation = null))

    companion object {
        private const val NAV = "nav"
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                MahjongViewModel(RoomSessionRepository(Store.get(app).sessions()), createSavedStateHandle())
            }
        }
    }
}
