@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.Word
import kotlin.random.Random

private fun deckWords(app: AppServices, deck: String): List<Word> {
    val all = app.content.words
    val p = app.store.progress
    val today = app.store.today()
    return when (deck) {
        "all" -> all
        "bookmarks" -> all.filter { it.jp in app.p2.state.bookmarks }
        "due" -> all.filter { w -> p.items["v:${w.jp}"]?.let { it.due <= today } == true }
        else -> all.filter { it.category == deck }
    }
}

@Composable
fun SmartFlashcardsScreen(app: AppServices, nav: Nav) {
    var deck by rememberSaveable { mutableStateOf("all") }
    var direction by rememberSaveable { mutableStateOf("jp") }
    var started by remember { mutableIntStateOf(0) }
    if (started > 0) {
        key(started) {
            CardSession(app, deck, direction, onClose = { started = 0 }, onAgain = { started++ })
        }
        return
    }
    val p = app.store.progress
    val today = app.store.today()
    val words = deckWords(app, deck)
    val boxes = Phase2Rules.boxCounts(p)
    val dueNow = app.content.words.count { w -> p.items["v:${w.jp}"]?.let { it.due <= today } == true }
    val learning = app.content.words.count { p.items["v:${it.jp}"] != null }
    val mastered = app.content.words.count { (p.items["v:${it.jp}"]?.box ?: 0) >= Rules.MASTERED_BOX }

    Page("Smart flashcards", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("A simple spaced-repetition system. Words you miss come back sooner and more often; words you find easy are shown less and less. Your ratings update the same review schedule as the rest of the app.", style = MaterialTheme.typography.bodyMedium)
                Text("$learning of ${app.content.words.size} words started · $mastered mastered · $dueNow due today", style = MaterialTheme.typography.titleSmall)
                ProgressBar(mastered.toFloat() / app.content.words.size)
                Text("Review boxes (0 = new or missed, 5 = best known): " + boxes.joinToString("  ") { it.toString() }, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            SectionCard {
                Text("Choose cards", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = deck == "all", onClick = { deck = "all" }, label = { Text("All words") })
                    FilterChip(selected = deck == "due", onClick = { deck = "due" }, label = { Text("Due ($dueNow)") })
                    FilterChip(selected = deck == "bookmarks", onClick = { deck = "bookmarks" }, label = { Text("★ Bookmarked (${app.p2.state.bookmarks.size})") })
                    app.content.categories.forEach { c ->
                        FilterChip(selected = deck == c.id, onClick = { deck = c.id }, label = { Text("${c.emoji} ${c.title}") })
                    }
                }
                Text("Direction", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = direction == "jp", onClick = { direction = "jp" }, label = { Text("Japanese → English") })
                    FilterChip(selected = direction == "en", onClick = { direction = "en" }, label = { Text("English → Japanese") })
                    FilterChip(selected = direction == "mix", onClick = { direction = "mix" }, label = { Text("Mixed") })
                }
                Text("${words.size} words in this deck", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { started++ }, enabled = words.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                    Text("Start review")
                }
                if (words.isEmpty()) {
                    Text(
                        when (deck) {
                            "due" -> "Nothing is due right now. Pick another deck or come back tomorrow."
                            "bookmarks" -> "Bookmark words with ☆ on a card or in the Bookmarks list."
                            else -> "No words here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CardSession(app: AppServices, deck: String, direction: String, onClose: () -> Unit, onAgain: () -> Unit) {
    val cards = remember {
        val today = app.store.today()
        val pool = deckWords(app, deck)
        Phase2Rules.pickCards(pool, app.store.progress, today, Random.Default, 15, 5)
    }
    val reversed = remember { cards.map { direction == "en" || (direction == "mix" && Random.nextBoolean()) } }
    var index by remember { mutableIntStateOf(0) }
    var revealed by remember(index) { mutableStateOf(false) }
    var showRomaji by remember { mutableStateOf(app.store.progress.showRomaji) }
    val tally = remember { mutableStateListOf(0, 0, 0) } // again, good, easy

    fun rate(word: Word, rating: Int) {
        val today = app.store.today()
        val id = "v:${word.jp}"
        app.store.update { p ->
            val answered = Rules.answer(p, id, rating > 0, today)
            if (rating == 2) Phase2Rules.makeEasier(answered, id, today) else answered
        }
        app.p2.bump("cards")
        tally[rating] = tally[rating] + 1
        index++
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("✕ Close") }
            if (cards.isNotEmpty()) ProgressBar(index.toFloat() / cards.size)
        }
        if (cards.isEmpty()) {
            SectionCard { Text("No cards to review in this deck.") }
            return@Column
        }
        if (index >= cards.size) {
            SectionCard {
                Text("🌸 Review complete!", style = MaterialTheme.typography.headlineSmall)
                Text("${cards.size} cards · again ${tally[0]} · good ${tally[1]} · easy ${tally[2]}")
                Text("Missed cards will return soon. Easy ones will wait longer.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onAgain, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
            return@Column
        }
        val word = cards[index]
        val back = reversed[index]
        val bookmarked = word.jp in app.p2.state.bookmarks
        val stat = app.store.progress.items["v:${word.jp}"]

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Card ${index + 1} of ${cards.size}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            FilterChip(selected = showRomaji, onClick = { showRomaji = !showRomaji }, label = { Text("Romaji") })
            IconToggleText(bookmarked) { app.p2.toggleBookmark(word.jp) }
        }
        Text(
            if (stat == null) "New word" else "Box ${stat.box} · seen ${stat.seen}× · missed ${stat.wrong}×",
            style = MaterialTheme.typography.bodySmall,
        )
        SectionCard {
            if (!back) {
                Text(word.jp, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (revealed) {
                    if (word.kana != word.jp) Text(word.kana, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (showRomaji) Text(word.romaji, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text(word.english, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else if (showRomaji) {
                    Text(word.romaji, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            } else {
                Text(word.english, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (revealed) {
                    Text(word.jp, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (word.kana != word.jp) Text(word.kana, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (showRomaji) Text(word.romaji, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            if (revealed) {
                Text(word.sentence, style = MaterialTheme.typography.bodyMedium)
                Text(word.sentenceEnglish, style = MaterialTheme.typography.bodySmall)
            }
            if (revealed || !back) SpeakButtons(app.speaker, word.kana)
        }
        if (!revealed) {
            Button(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth()) { Text("Show answer") }
        } else {
            Text("How well did you know it?", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { rate(word, 0) }, modifier = Modifier.weight(1f)) { Text("Again") }
                FilledTonalButton(onClick = { rate(word, 1) }, modifier = Modifier.weight(1f)) { Text("Good") }
                Button(onClick = { rate(word, 2) }, modifier = Modifier.weight(1f)) { Text("Easy") }
            }
            Text("Again: back soon · Good: next box · Easy: skips ahead", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun IconToggleText(on: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(if (on) "★" else "☆", style = MaterialTheme.typography.headlineSmall) }
}
