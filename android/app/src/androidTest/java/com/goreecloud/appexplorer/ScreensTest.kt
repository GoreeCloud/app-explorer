package com.goreecloud.appexplorer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** App Explorer's own menu and its waiting screens, on a real Android. */
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val clipboard by lazy { rule.activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    private fun copied(): String? { rule.waitForIdle(); return rule.runOnUiThread { clipboard.primaryClip?.getItemAt(0)?.text?.toString() } }
    private fun put(text: String) { rule.waitForIdle(); rule.runOnUiThread { clipboard.setPrimaryClip(ClipData.newPlainText("", text)) } }

    @OptIn(ExperimentalFoundationApi::class)
    @Before fun begin() { ComposeFoundationFlags.isNewContextMenuEnabled = true }

    @Test fun theOwnMenuCopiesWordsAndFindsAppsWithoutTouchingTheClipboard() {
        var found: String? = null
        rule.setContent { ExplorerTheme(false, true) { Column(Modifier.fillMaxSize().padding(40.dp)) { OwnMenu(onFind = { found = it }) { SelectionContainer { Text("Lantern shines", Modifier.testTag("words")) } } } } }
        put("before")
        rule.onNodeWithTag("words").performTouchInput { longClick(Offset(12f, centerY)) }
        for (label in listOf("Copy", "Select all", "Find apps with these words", "Share")) rule.onNodeWithText(label).assertIsDisplayed()
        rule.onNodeWithText("Find apps with these words").performClick()
        rule.waitUntil(5000) { found != null }
        assertEquals("Lantern", found)
        assertEquals("the clipboard is not for this", "before", copied())
        rule.onNodeWithTag("words").performTouchInput { longClick(Offset(12f, centerY)) }
        rule.onNodeWithText("Copy").performClick()
        rule.waitUntil(5000) { copied() == "Lantern" }
    }

    @Test fun theSearchFieldPastesOnlyCleanWords() {
        var text by mutableStateOf("")
        var searched = false
        rule.setContent { ExplorerTheme(true, true) { Column(Modifier.fillMaxSize().padding(40.dp)) { OwnMenu(onPasted = { searched = true }) { BasicTextField(text, { text = clean(it) }, Modifier.testTag("field")) } } } }
        put("  music\n\tplayer\u0000 ")
        rule.onNodeWithTag("field").performClick()
        rule.onNodeWithTag("field").performTouchInput { longClick() }
        rule.onNodeWithText("Paste and search").assertIsDisplayed()
        rule.onNodeWithText("Paste and search").performClick()
        rule.waitUntil(5000) { text.isNotEmpty() && searched }
        assertEquals("music  player  ", text)
        assertEquals(80, clean("x".repeat(500)).length)
    }

    @Test fun saysWhenNobodyAnswersAndStartsAgainWithASign() {
        var heard by mutableIntStateOf(0)
        rule.setContent { ExplorerTheme(false, true) { if (silent(true, heard, 1500)) Nobody { heard++ } else ListOutline(true) } }
        rule.onNodeWithContentDescription("Loading apps").assertIsDisplayed()
        rule.waitUntil(8000) { rule.onAllNodesWithTextCount("Nobody answers") == 1 }
        rule.onNodeWithText("Try again").performClick()
        rule.onNodeWithContentDescription("Loading apps").assertIsDisplayed()
        assertTrue(heard == 1)
    }

    @Test fun theMenuOfAnAppSharesItsNameWhenThereIsNoPage() {
        rule.setContent { ExplorerTheme(false, true) { Column(Modifier.fillMaxSize().padding(20.dp)) { AppRow("FDroid", null, "Lantern", "Shines", "From F-Droid", { }, id = "test.not.there") { } } } }
        rule.onNodeWithText("Lantern", substring = false, useUnmergedTree = true).performTouchInput { longClick() }
        rule.onNodeWithText("Copy name").performClick()
        rule.waitUntil(5000) { copied() == "Lantern" }
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextCount(text: String) = onAllNodes(androidx.compose.ui.test.hasText(text)).fetchSemanticsNodes().size
