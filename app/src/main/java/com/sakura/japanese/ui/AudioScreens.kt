@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One line of the audio library. [speak] is the exact text that is played (and the name of a recording). */
private class AudioRow(val title: String, val subtitle: String, val speak: String)

private fun compact(s: String) = s.replace(" ", "")

private fun rowsFor(app: AppServices, section: String): Pair<String, List<AudioRow>> {
    val c = app.content
    return when {
        section == "hiragana" -> "Hiragana" to app.quiz.deck("hiragana").map { AudioRow(it.jp, it.romaji, it.speak) }
        section == "katakana" -> "Katakana" to app.quiz.deck("katakana").map { AudioRow(it.jp, it.romaji, it.speak) }
        section.startsWith("vocab/") -> {
            val id = section.substringAfter('/')
            val title = c.categories.firstOrNull { it.id == id }?.title ?: "Vocabulary"
            title to c.words.filter { it.category == id }.map {
                AudioRow(if (it.jp == it.kana) it.jp else "${it.jp}（${it.kana}）", "${it.romaji} · ${it.english}", it.kana)
            }
        }
        section == "phrases" -> "Common phrases" to app.more.phrases.map { AudioRow(it.jp, "${it.romaji} · ${it.english}", compact(it.kana)) }
        section == "grammar" -> "Grammar examples" to c.grammar.flatMap { g ->
            g.examples.map { AudioRow(it.jp, "${g.title} · ${it.english}", compact(it.kana)) }
        }
        section == "conversation" -> "Conversation lines" to app.more.conversations.flatMap { cv ->
            cv.steps.filterIsInstance<com.sakura.japanese.data.ConvoStep.Npc>().map {
                AudioRow(it.jp, "${cv.title} · ${it.english}", compact(it.kana))
            }
        }
        section == "dialogues" -> "Listening dialogues" to app.study.dialogues.flatMap { d ->
            d.lines.map { AudioRow(it.jp, "${d.title} · ${it.english}", compact(it.kana)) }
        }
        else -> "Audio" to emptyList()
    }
}

@Composable
fun AudioScreen(app: AppServices, nav: Nav, section: String) {
    if (section.isEmpty()) AudioHome(app, nav) else AudioList(app, nav, section)
}

@Composable
private fun AudioHome(app: AppServices, nav: Nav) {
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            val infoBefore = app.audio.packInfo().size
            scope.launch {
                val result = withContext(Dispatchers.IO) { runCatching { app.audio.importPack(uri) } }
                busy = false
                val noLicence = app.audio.packInfo().size == infoBefore
                message = result.fold(
                    {
                        "Imported $it audio file(s)." +
                            if (noLicence) " This pack had no licence or credits file. Make sure you have the right to use it." else ""
                    },
                    { "Could not import: ${it.message ?: "unknown error"}" },
                )
            }
        }
    }
    val installed = app.audio.installedCount()

    Page("Offline audio", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("🤖 Synthetic voice by default", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Everything below plays with your phone's own text-to-speech engine. It works offline once a Japanese voice is installed, " +
                        "but it is a computer-generated voice, not a native speaker. It can mispronounce words, and the app labels it that way.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Sakura Japanese does not ship recordings of native speakers, because no freely licensed, complete set was available to bundle. " +
                        "If you have your own recordings, you can import them (below). Recorded lines are marked 🎙 and are used instead of the synthetic voice.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (app.speaker.status == com.sakura.japanese.audio.Speaker.Status.UNAVAILABLE) VoiceMissing(app.speaker)
            }
        }
        item { Text("Listen", style = MaterialTheme.typography.titleMedium) }
        item { MenuCard("Hiragana", "Every hiragana sound", "あ") { nav.go("audio/hiragana") } }
        item { MenuCard("Katakana", "Every katakana sound", "ア") { nav.go("audio/katakana") } }
        app.content.categories.forEach { cat ->
            item { MenuCard("Vocabulary: ${cat.title}", "", cat.emoji) { nav.go("audio/vocab/${cat.id}") } }
        }
        item { MenuCard("Common phrases", "${app.more.phrases.size} everyday phrases", "💬") { nav.go("audio/phrases") } }
        item { MenuCard("Grammar examples", "Example sentences from the grammar lessons", "📘") { nav.go("audio/grammar") } }
        item { MenuCard("Listening dialogues", "${app.study.dialogues.size} dialogues, line by line", "🎧") { nav.go("audio/dialogues") } }
        item { MenuCard("Conversation lines", "What Sakura-sensei says in the conversations", "🗣️") { nav.go("audio/conversation") } }
        item { Text("Your own recordings (optional)", style = MaterialTheme.typography.titleMedium) }
        item {
            SectionCard {
                Text("🎙 $installed recording(s) installed", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Make a ZIP file of mp3, ogg, m4a, wav or opus files. Name each file after the exact text that is spoken, for example ありがとう.mp3 or みず.m4a. Single kana are looked up by their katakana form, so name them ア.mp3, イ.mp3 and so on (this covers hiragana and katakana). " +
                        "The kana shown under each word is the name to use. Files stay on this phone; the app has no internet permission and sends nothing anywhere.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "Only import audio you have the right to use: your own recordings, or packs whose licence allows it. " +
                        "If the ZIP contains a LICENSE, README or CREDITS text file, the app keeps it and shows it below.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = { confirmImport = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(if (busy) "Importing…" else "Import a ZIP of recordings")
                }
                if (installed > 0) OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) { Text("Remove imported recordings") }
                if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodySmall)
            }
        }
        val info = app.audio.packInfo()
        if (info.isNotEmpty()) {
            item { Text("Licence and credits of your packs", style = MaterialTheme.typography.titleMedium) }
            info.forEach { (name, text) ->
                item {
                    SectionCard {
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        Text(text.take(2500) + if (text.length > 2500) "…" else "", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    if (confirmImport) {
        AlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text("Import audio pack") },
            text = { Text("Do you have the right to use the recordings in this ZIP file? Packs of other people's audio may be protected by copyright. The files are copied only onto this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    picker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }) { Text("Yes, choose a ZIP") }
            },
            dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancel") } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Remove recordings?") },
            text = { Text("Only the audio files you imported are deleted. Your progress is not affected.") },
            confirmButton = { TextButton(onClick = { app.audio.clear(); confirmClear = false; message = "Recordings removed." }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun AudioList(app: AppServices, nav: Nav, section: String) {
    val (title, rows) = remember(section) { rowsFor(app, section) }
    @Suppress("UNUSED_VARIABLE") val touch = app.audio.version
    Page(title, onBack = { nav.back() }) {
        item {
            Text("🎙 = your imported recording · 🤖 = synthetic text-to-speech voice", style = MaterialTheme.typography.bodySmall)
        }
        rows.forEach { r ->
            item {
                val recorded = app.audio.hasRecording(r.speak)
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = MaterialTheme.typography.titleMedium)
                            Text(r.subtitle, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(if (recorded) "🎙" else "🤖")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { app.speaker.speak(r.speak) }) { Text("🔊 Play") }
                        if (!recorded) OutlinedButton(onClick = { app.speaker.speak(r.speak, slow = true) }) { Text("🐢 Slow") }
                    }
                }
            }
        }
    }
}
