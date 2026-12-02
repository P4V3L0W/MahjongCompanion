package com.example.mahjongcompanion

import java.io.Serializable

enum class Screen(val label: Int) {
    HOME(R.string.home), NEW(R.string.new_session), HISTORY(R.string.history), TABLE(R.string.hand), ENTRY(R.string.entry),
    SCORES(R.string.scores), CELL(R.string.hand), SETTINGS(R.string.settings), PLAY_GUIDE(R.string.play_guide),
    SCORE_GUIDE(R.string.score_guide), TILES(R.string.tiles), GLOSSARY(R.string.glossary)
}
val guides = listOf(Screen.PLAY_GUIDE, Screen.SCORE_GUIDE, Screen.TILES, Screen.GLOSSARY)
/** Screens that only make sense with a valid selected session. */
val sessionScreens = setOf(Screen.TABLE, Screen.ENTRY, Screen.SCORES, Screen.CELL, Screen.SETTINGS)

enum class Confirmation { UNDO, RESTART, DELETE }

/** Navigation state; kept in SavedStateHandle so it survives process death. */
data class Nav(
    val screen: Screen = Screen.HOME,
    val id: String = "",
    val round: Int = 0,
    val index: Int = 0,
    val seat: Int = 0,
    val mode: EntryMode = EntryMode.WIN,
    val origin: Screen = Screen.TABLE,
    val guideOrigin: Screen = Screen.HOME,
    val scoreOrigin: Screen = Screen.TABLE,
    val confirmation: Confirmation? = null,
    val pendingDelete: String = ""
) : Serializable {
    fun back() = copy(screen = when (screen) {
        Screen.ENTRY -> origin
        Screen.CELL -> Screen.SCORES
        Screen.SCORES -> scoreOrigin
        Screen.SETTINGS -> Screen.TABLE
        in guides -> guideOrigin
        else -> Screen.HOME
    })
}
