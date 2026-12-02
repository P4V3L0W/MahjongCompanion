package com.example.mahjongcompanion

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MahjongViewModelTest {
    private class FakeRepo(var sessions: List<SessionRecord> = emptyList()) : SessionRepository {
        var failList = false
        var failSave = false
        val deleted = mutableListOf<String>()
        override suspend fun list(): List<SessionRecord> { if (failList) error("list"); return sessions }
        override suspend fun save(id: String, game: Game): SessionRecord.Valid {
            if (failSave) error("save")
            return SessionRecord.Valid(id, 1, game, game.replay())
        }
        override suspend fun delete(id: String) { if (failSave) error("delete"); deleted += id }
    }

    private val players = Game(names = listOf("A", "B", "C", "D"))
    private val stored = SessionRecord.Valid("a", 1, players, players.replay())

    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun backRoutesToOrigins() {
        assertEquals(Screen.TABLE, Nav(screen = Screen.ENTRY, origin = Screen.TABLE).back().screen)
        assertEquals(Screen.SCORES, Nav(screen = Screen.CELL).back().screen)
        assertEquals(Screen.HISTORY, Nav(screen = Screen.SCORES, scoreOrigin = Screen.HISTORY).back().screen)
        assertEquals(Screen.TABLE, Nav(screen = Screen.SETTINGS).back().screen)
        assertEquals(Screen.TABLE, Nav(screen = guides.first(), guideOrigin = Screen.TABLE).back().screen)
        assertEquals(Screen.HOME, Nav(screen = Screen.HISTORY).back().screen)
    }

    @Test fun loadsSessionsAndSuggestions() {
        val model = MahjongViewModel(FakeRepo(listOf(stored, SessionRecord.Damaged("b", 1))), SavedStateHandle())
        val state = model.state.value
        assertTrue(state.loaded)
        assertEquals("a", state.recent?.id)
        assertEquals(listOf("A", "B", "C", "D"), state.suggestions.map { it.name })
    }

    @Test fun loadFailureCanBeRetried() {
        val repo = FakeRepo(listOf(stored)).apply { failList = true }
        val model = MahjongViewModel(repo, SavedStateHandle())
        assertEquals(R.string.load_error, model.state.value.error?.resource)
        repo.failList = false
        model.retry()
        assertNull(model.state.value.error)
        assertTrue(model.state.value.loaded)
    }

    @Test fun newSessionIsSavedAndSelected() {
        val model = MahjongViewModel(FakeRepo(), SavedStateHandle())
        model.show(Screen.NEW)
        model.saveSettings(players)
        val state = model.state.value
        assertEquals(Screen.TABLE, state.nav.screen)
        assertEquals(players, state.game)
        assertFalse(state.busy)
        assertEquals(1, state.sessions.size)
    }

    @Test fun saveFailureShowsErrorAndClearsBusy() {
        val model = MahjongViewModel(FakeRepo(listOf(stored)).apply { failSave = true }, SavedStateHandle())
        model.open("a")
        model.nextHand()
        val state = model.state.value
        assertEquals(R.string.save_error, state.error?.resource)
        assertFalse(state.busy)
        assertEquals(1, state.game.rounds.size)
    }

    @Test fun missingSelectionFallsBackHome() {
        val handle = SavedStateHandle(mapOf("nav" to Nav(screen = Screen.TABLE, id = "gone")))
        val model = MahjongViewModel(FakeRepo(listOf(stored)), handle)
        assertEquals(Screen.HOME, model.state.value.nav.screen)
    }

    @Test fun damagedSessionCanBeDeleted() {
        val repo = FakeRepo(listOf(stored, SessionRecord.Damaged("b", 1)))
        val model = MahjongViewModel(repo, SavedStateHandle())
        model.askDelete("b")
        assertEquals(Confirmation.DELETE, model.state.value.nav.confirmation)
        model.confirm()
        assertEquals(listOf("b"), repo.deleted)
        assertEquals(listOf("a"), model.state.value.sessions.map { it.id })
        assertNull(model.state.value.nav.confirmation)
    }

    @Test fun deleteFailureKeepsSession() {
        val repo = FakeRepo(listOf(SessionRecord.Damaged("b", 1))).apply { failSave = true }
        val model = MahjongViewModel(repo, SavedStateHandle())
        model.askDelete("b")
        model.confirm()
        assertEquals(R.string.delete_error, model.state.value.error?.resource)
        assertEquals(1, model.state.value.sessions.size)
        assertFalse(model.state.value.busy)
    }

    @Test fun navigationSurvivesRecreation() {
        val handle = SavedStateHandle()
        val repo = FakeRepo(listOf(stored))
        MahjongViewModel(repo, handle).apply { open("a"); showScores() }
        val restored = MahjongViewModel(repo, handle).state.value.nav
        assertEquals(Screen.SCORES, restored.screen)
        assertEquals(Screen.TABLE, restored.scoreOrigin)
    }
}
