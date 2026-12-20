@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Romaji
import com.sakura.japanese.data.Rules

/** One typing question. [answer] is kana; [alsoAccept] may hold the kanji spelling. */
private class KbItem(
    val prompt: String,
    val hint: String,
    val answer: String,
    val alsoAccept: List<String>,
    val romaji: String,
    val speak: String,
    val katakana: Boolean,
)

private val modes = listOf(
    "hiragana" to "Hiragana",
    "katakana" to "Katakana",
    "vocab" to "Vocabulary",
    "sentence" to "Sentences",
    "en2jp" to "English → Japanese",
)

private fun modeHelp(mode: String) = when (mode) {
    "hiragana" -> "You see a hiragana character. Type its sound (for example ka) and watch it turn into kana."
    "katakana" -> "You see a katakana character. Type its sound and watch it turn into katakana."
    "vocab" -> "You see a Japanese word. Type its reading in kana."
    "sentence" -> "You see a Japanese sentence. Type its reading in kana. Particles は, を, へ may be typed as wa, o, e."
    else -> "You see English. Type the Japanese in kana. Use the hint if you get stuck."
}

private fun makeItems(app: AppServices, mode: String): List<KbItem> {
    val c = app.content
    return when (mode) {
        "hiragana", "katakana" -> {
            val script = if (mode == "hiragana") "H" else "K"
            c.kana.filter { it.script == script }.shuffled().take(12).map {
                KbItem(it.char, "Sound: ${it.romaji}", it.char, emptyList(), it.romaji, it.char, mode == "katakana")
            }
        }
        "vocab" -> c.words.shuffled().take(10).map {
            KbItem(it.jp, it.english, it.kana, emptyList(), it.romaji, it.kana, false)
        }
        "sentence" -> c.words.filter { it.sentenceKana.isNotBlank() }.shuffled().take(8).map {
            KbItem(it.sentence, it.sentenceEnglish, it.sentenceKana, emptyList(), it.sentenceRomaji, it.sentenceKana.replace(" ", ""), false)
        }
        else -> {
            val words = c.words.shuffled().take(6).map {
                KbItem(it.english, "Starts with: ${it.kana.take(1)}", it.kana, listOf(it.jp), it.romaji, it.kana, false)
            }
            val sentences = c.words.filter { it.sentenceKana.isNotBlank() }.shuffled().take(4).map {
                KbItem(it.sentenceEnglish, "Starts with: ${it.sentenceKana.take(2)}", it.sentenceKana, listOf(it.sentence), it.sentenceRomaji, it.sentenceKana.replace(" ", ""), false)
            }
            (words + sentences).shuffled()
        }
    }
}

private fun isCorrect(item: KbItem, typed: String): Boolean {
    if (typed.isBlank()) return false
    if (typed.trim() in item.alsoAccept) return true
    return Romaji.looseParticles(typed) == Romaji.looseParticles(item.answer)
}

private val palette = "あいうえおかきくけこさしすせそたちつてとなにぬねのはひふへほまみむめもやゆよらりるれろわをんっゃゅょー"

@Composable
fun KeyboardScreen(app: AppServices, nav: Nav) {
    var mode by rememberSaveable { mutableStateOf("") }
    if (mode.isEmpty()) {
        Page("Japanese typing practice", onBack = { nav.back() }) {
            item {
                SectionCard {
                    Text(
                        "Practise typing Japanese without changing your phone's keyboard. Type with normal letters (romaji) and the app converts them to kana as you go. " +
                            "If you already use a Japanese keyboard, that works too.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text("This does not install or replace any keyboard and changes no system settings.", style = MaterialTheme.typography.bodySmall)
                }
            }
            modes.forEach { (id, title) ->
                item { MenuCard(title, modeHelp(id), "⌨️") { mode = id } }
            }
        }
        return
    }
    KeyboardRound(app, mode, onClose = { mode = "" })
}

@Composable
private fun KeyboardRound(app: AppServices, mode: String, onClose: () -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val items = remember(mode, round) { makeItems(app, mode) }
    var index by remember(items) { mutableIntStateOf(0) }
    var score by remember(items) { mutableIntStateOf(0) }
    var checked by remember(items, index) { mutableStateOf<Boolean?>(null) }
    var raw by remember(items, index) { mutableStateOf("") }
    var showPalette by rememberSaveable { mutableStateOf(false) }
    var showHint by remember(items, index) { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("✕ Close") }
            ProgressBar((index + if (checked != null) 1 else 0).toFloat() / items.size)
        }
        if (index >= items.size) {
            SectionCard {
                Text(if (score * 100 / items.size >= 80) "🌸 すごい！ Great typing!" else "がんばって！ Keep practising!", style = MaterialTheme.typography.headlineSmall)
                Text("$score of ${items.size} correct", style = MaterialTheme.typography.titleLarge)
                Button(onClick = { round++ }, modifier = Modifier.fillMaxWidth()) { Text("Another round") }
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
            return@Column
        }
        val item = items[index]
        val typed = Romaji.toKana(raw, katakana = item.katakana, final = checked != null)
        fun submitAnswer() {
            val ok = isCorrect(item, Romaji.toKana(raw, katakana = item.katakana, final = true))
            checked = ok
            if (ok) {
                score++
                app.p2.bump("kb_ok")
                app.store.update { Rules.addXp(it, 2, app.store.today()) }
            }
        }
        Text(modeHelp(mode), style = MaterialTheme.typography.bodySmall)
        SectionCard {
            Text(
                item.prompt,
                fontSize = if (item.prompt.length > 8) 24.sp else 48.sp,
                lineHeight = if (item.prompt.length > 8) 32.sp else 60.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (mode == "vocab" || mode == "sentence") {
                Text(item.hint, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else if (showHint || checked != null) {
                Text(item.hint, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
        }
        OutlinedTextField(
            value = raw,
            onValueChange = { if (checked == null) raw = it },
            label = { Text("Type here (romaji or kana)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (raw.isNotBlank() && checked == null) submitAnswer() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            if (typed.isEmpty()) "Your kana will appear here" else typed,
            style = MaterialTheme.typography.headlineSmall,
            color = if (typed.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { showPalette = !showPalette }) { Text(if (showPalette) "Hide kana palette" else "Show kana palette") }
            if (mode == "en2jp" && checked == null) TextButton(onClick = { showHint = true }) { Text("💡 Hint") }
            if (raw.isNotEmpty() && checked == null) TextButton(onClick = { raw = raw.dropLast(1) }) { Text("⌫") }
        }
        if (showPalette && checked == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                palette.forEach { ch ->
                    val shown = if (item.katakana) Romaji.toKatakana(ch.toString()) else ch.toString()
                    OutlinedButton(
                        onClick = { raw += shown },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp),
                    ) { Text(shown, fontSize = 18.sp) }
                }
            }
        }
        val result = checked
        if (result == null) {
            Button(
                onClick = { submitAnswer() },
                enabled = raw.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Check") }
        } else {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (result) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer,
                ),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (result) "⭕ Correct! +2 XP" else "❌ Not quite", style = MaterialTheme.typography.titleMedium)
                    if (!result) Text("You typed: ${typed.ifEmpty { raw }}")
                    Text("Answer: ${item.answer}")
                    if (app.store.progress.showRomaji) Text("Romaji: ${item.romaji}", style = MaterialTheme.typography.bodySmall)
                    if (item.speak.isNotEmpty()) SpeakButtons(app.speaker, item.speak)
                }
            }
            Button(onClick = { index++ }, modifier = Modifier.fillMaxWidth()) {
                Text(if (index == items.lastIndex) "Finish" else "Next")
            }
        }
    }
}
