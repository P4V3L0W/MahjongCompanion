package com.example.mahjongcompanion

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class TableTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun tap(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
    private fun await(text: String, prefix: Boolean=false) = ui.waitUntil(10000) { ui.onAllNodesWithText(text,substring=prefix).fetchSemanticsNodes().isNotEmpty() }
    private fun icon(label: String) = ui.onNodeWithContentDescription(label).performClick()
    private fun newSession() { await("＋ Neue Session"); tap("＋ Neue Session") }
    private fun claimKong() {
        await("Kong"); tap("Kong")
        tap("🐉 Ost"); tap("Drei + fremder Abwurf"); ui.onAllNodesWithText("🐯 Süd").onLast().performScrollTo().performClick(); tap("Buchen")
        await("Runde neu starten"); ui.onNodeWithText("+2").assertExists()
    }

    @Test fun recordKongReopenSessionAndSettleWall() {
        newSession(); tap("Speichern"); claimKong()
        ui.activityRule.scenario.recreate(); await("Runde neu starten"); ui.onNodeWithText("Zurück").performClick(); await("Weiterspielen",true)
        ui.onNodeWithText("Weiterspielen",substring=true).performClick(); tap("Mauer leer")
        for(index in 0..3) ui.onAllNodesWithText("Nicht bereit")[index].performScrollTo().performClick()
        tap("Buchen"); await("Gesamt")
        ui.onNodeWithText("Beendet").assertExists()
    }

    @Test fun customizeSessionAndRestartRound() {
        newSession()
        ui.onNodeWithText("Sessionname").performScrollTo().performTextInput("Freitagstisch")
        ui.onNodeWithText("Ost").performScrollTo().performTextInput("Alex")
        ui.onNodeWithContentDescription("Emoji für Ost auswählen · 🐉").performScrollTo().performClick()
        ui.onNodeWithText("🐲").performClick()
        tap("Keine"); ui.onNodeWithText("€").performClick()
        ui.onNodeWithText("Wert pro Punkt").performScrollTo().performTextInput("5")
        tap("Speichern"); await("Freitagstisch")
        ui.onNodeWithText("🐲 Alex").assertExists()
        icon("Punktetabelle"); await("Gesamt"); ui.onNodeWithText("Zurück").performClick()
        tap("Kong"); tap("🐲 Alex"); tap("Vier selbst gezogen"); tap("Buchen"); await("+6")
        tap("Runde neu starten"); ui.onAllNodesWithText("Runde neu starten").onLast().performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithText("0").fetchSemanticsNodes().size==4 }
        icon("Sessioneinstellungen"); await("Wert pro Punkt"); ui.onNodeWithText("€").assertExists()
        icon("Menü"); ui.onNodeWithText("Steine").performClick(); await("一万")
    }
}
