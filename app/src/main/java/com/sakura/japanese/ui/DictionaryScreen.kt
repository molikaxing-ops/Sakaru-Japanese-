package com.sakura.japanese.ui

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.DictEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val LIMIT = 60

/** Lower rank is a better match; null means no match. */
private fun rank(e: DictEntry, q: String): Int? {
    val english = e.english.lowercase()
    val romaji = e.romaji.replace(" ", "")
    val compact = q.replace(" ", "")
    return when {
        e.jp == q || e.kana == q || romaji == compact -> 0
        english.split(';', ',').any { it.trim() == q || it.trim() == "to $q" } -> 1
        e.jp.startsWith(q) || e.kana.startsWith(q) || romaji.startsWith(compact) -> 2
        q.length >= 3 && english.contains(q) -> 3
        q.any { it.code > 0x3000 } && (e.jp.contains(q) || e.kana.contains(q)) -> 4
        else -> null
    }
}

@Composable
fun DictionaryScreen(app: AppServices, nav: Nav) {
    var query by rememberSaveable { mutableStateOf("") }
    val results by produceState<List<DictEntry>?>(initialValue = null, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            value = emptyList()
            return@produceState
        }
        value = null
        delay(200) // wait for typing to pause
        value = withContext(Dispatchers.Default) {
            val course = app.content.words.map { DictEntry(it.jp, it.kana, it.romaji, it.english) } +
                app.content.kanji.map { k ->
                    val readings = listOf(k.onyomi, k.kunyomi.replace("-", "")).filter { it.isNotEmpty() }
                    DictEntry(k.char, readings.joinToString("、"), "", k.meaning)
                }
            (course + app.content.dictionary)
                .mapNotNull { e -> rank(e, q)?.let { it to e } }
                .sortedBy { it.first }
                .map { it.second }
                .distinctBy { it.jp to it.kana }
                .take(LIMIT)
        }
    }

    Page("Dictionary") {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Japanese, romaji or English") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        val list = results
        when {
            query.isBlank() -> item { Text("Search course words, kanji and common words from JMdict. Works offline.") }
            list == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            list.isEmpty() -> item { Text("No match. Try another spelling.") }
            else -> list.forEach { e ->
                item {
                    SectionCard {
                        Text(if (e.jp == e.kana) e.jp else "${e.jp}（${e.kana}）", style = MaterialTheme.typography.titleLarge)
                        if (e.romaji.isNotEmpty()) Text(e.romaji, color = MaterialTheme.colorScheme.primary)
                        Text(e.english)
                        SpeakButtons(app.speaker, e.kana)
                        if (app.content.kanji.any { it.char == e.jp }) {
                            TextButton(onClick = { nav.go("kanjiDetail/${e.jp}") }) { Text("Kanji details") }
                        }
                    }
                }
            }
        }
    }
}
