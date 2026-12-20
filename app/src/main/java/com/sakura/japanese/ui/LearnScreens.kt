@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sakura.japanese.AppServices
import com.sakura.japanese.data.Kana
import com.sakura.japanese.data.Rules
import com.sakura.japanese.data.Word

/** Remembers that a lesson was opened, for "Recently studied". */
@Composable
private fun Visit(app: AppServices, id: String) {
    LaunchedEffect(id) { app.store.update { Rules.visit(it, id) } }
}

/** Quiz, flashcard and typing buttons shown on each lesson. */
@Composable
private fun PracticeButtons(app: AppServices, nav: Nav, lessonId: String) {
    SectionCard {
        val done = lessonId in app.store.progress.lessons
        Text(
            if (done) "✅ Lesson completed" else "Score 80% or more on the quiz to complete this lesson.",
            style = MaterialTheme.typography.bodySmall,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { nav.go("session/quiz/$lessonId") }) { Text("Take quiz") }
            OutlinedButton(onClick = { nav.go("flashcards/$lessonId") }) { Text("Flashcards") }
            OutlinedButton(onClick = { nav.go("session/typing/$lessonId") }) { Text("Typing") }
        }
    }
}

@Composable
fun LearnScreen(app: AppServices, nav: Nav) {
    Page("Learn") {
        item { MenuCard("Hiragana", "Start here: the first Japanese alphabet", "あ") { nav.go("kana/H/basic") } }
        item { MenuCard("Katakana", "For foreign words and names", "ア") { nav.go("kana/K/basic") } }
        item { MenuCard("Vocabulary", "${app.content.words.size} words in ${app.content.categories.size} topics", "語") { nav.go("vocabulary") } }
        item { MenuCard("Grammar", "${app.content.grammar.size} short lessons with examples", "文") { nav.go("grammarList") } }
        item { MenuCard("Kanji", "${app.content.kanji.size} beginner characters", "漢") { nav.go("kanjiList") } }
        item { MenuCard("Listening", "Words and sentences, normal or slow", "耳") { nav.go("listening") } }
        item { MenuCard("JLPT paths", "N5 to N1", "道") { nav.go("jlpt") } }
        phase2LearnItems(app, nav)
    }
}

@Composable
fun KanaScreen(app: AppServices, nav: Nav, script: String, group: String) {
    val lessonId = "kana/$script/$group"
    Visit(app, lessonId)
    val name = if (script == "H") "Hiragana" else "Katakana"
    val groups = buildList {
        add("basic" to "Basic")
        add("dakuten" to "Dakuten ゛゜")
        add("combo" to "Combinations")
        if (script == "K") add("extended" to "Modified sounds")
    }
    val kana = app.content.kana.filter { it.script == script && it.group == group }
    val columns = when (group) {
        "combo" -> 3
        "extended" -> 4
        else -> 5
    }

    Page(name, onBack = { nav.back() }) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { (id, label) ->
                    FilterChip(selected = id == group, onClick = { nav.replace("kana/$script/$id") }, label = { Text(label) })
                }
            }
        }
        item { Text("Tap a character to hear it, see its stroke order and practise writing.") }
        item { ResumeButtons(app, lessonId, kana.map { it.char }) { nav.go("char/$it") } }
        kana.groupBy { it.row }.toSortedMap().values.forEach { row ->
            item { KanaRow(row, columns, app.store.progress.showRomaji) { nav.go("char/$it") } }
        }
        item { PracticeButtons(app, nav, lessonId) }
        item {
            SectionCard {
                Text("Reading rules", style = MaterialTheme.typography.titleMedium)
                if (script == "H") {
                    Text("Small っ doubles the next consonant: きって (kitte, stamp).")
                    Text("Long vowels add a vowel: おかあさん (okaasan), せんせい (sensei).")
                    Text("Particles: は is read wa, へ is read e, を is read o.")
                } else {
                    Text("ー makes the vowel long: コーヒー (koohii, coffee).")
                    Text("Small ッ doubles the next consonant: サッカー (sakkaa, soccer).")
                }
            }
        }
        if (script == "K") {
            item { Text("Foreign words", style = MaterialTheme.typography.titleMedium) }
            app.content.foreignWords.forEach { w ->
                item {
                    SectionCard {
                        Text("${w.jp}  ·  ${w.romaji}", style = MaterialTheme.typography.titleLarge)
                        Text("${w.english} (from ${w.origin.replace('_', ' ')})")
                        SpeakButtons(app.speaker, w.jp)
                    }
                }
            }
        }
    }
}

@Composable
private fun KanaRow(row: List<Kana>, columns: Int, showRomaji: Boolean, onClick: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (col in 0 until columns) {
            val k = row.firstOrNull { it.col == col }
            if (k == null) {
                Spacer(Modifier.weight(1f))
            } else {
                Card(onClick = { onClick(k.char) }, modifier = Modifier.weight(1f)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(k.char, fontSize = 26.sp, lineHeight = 32.sp, maxLines = 1)
                        if (showRomaji) Text(k.romaji, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun CharacterScreen(app: AppServices, nav: Nav, char: String) {
    val kana = app.content.kana.firstOrNull { it.char == char } ?: return
    // Combination characters are two glyphs, each with its own strokes.
    val glyphs = char.map { it.toString() }
    var glyph by remember(char) { mutableIntStateOf(0) }
    val strokes = app.content.strokes[glyphs[glyph]].orEmpty()
    val sound = app.quiz.deck("all").first { it.id == "k:$char" }.speak
    val lessonId = "kana/${kana.script}/${kana.group}"
    val siblings = app.content.kana.filter { it.script == kana.script && it.group == kana.group }.map { it.char }

    Page(char, onBack = { nav.back() }, bottomBar = { CharacterNav(app, nav, "char", lessonId, siblings, char) }) {
        item {
            SectionCard {
                Text(char, fontSize = 72.sp, lineHeight = 88.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text(kana.romaji, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                SpeakButtons(app.speaker, sound)
                if (kana.word.isNotEmpty()) {
                    Text("Example: ${kana.word} (${kana.wordRomaji}) = ${kana.wordMeaning}")
                }
            }
        }
        if (glyphs.size > 1) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    glyphs.forEachIndexed { i, g ->
                        FilterChip(selected = i == glyph, onClick = { glyph = i }, label = { Text(g, fontSize = 22.sp, lineHeight = 28.sp) })
                    }
                }
            }
        }
        item {
            SectionCard {
                Text("Stroke order", style = MaterialTheme.typography.titleMedium)
                StrokeOrder(strokes, Modifier.fillMaxWidth())
            }
        }
        item { WritingSection(app, glyphs[glyph], strokes) }
    }
}

/** Previous / Next within a lesson, remembering the place for next time. */
@Composable
private fun CharacterNav(app: AppServices, nav: Nav, route: String, lessonId: String, chars: List<String>, char: String) {
    val index = chars.indexOf(char)
    // Looking something up in the dictionary should not move the lesson bookmark.
    LaunchedEffect(char) { if (nav.tab != "dictionary") app.extras.savePosition(lessonId, char) }
    LessonNavBar(
        index = index,
        total = chars.size,
        onPrevious = { nav.replace("$route/${chars[index - 1]}") },
        onNext = { nav.replace("$route/${chars[index + 1]}") },
        onFinish = {
            // The page is still on screen while it fades out, so ignore a second tap.
            if (nav.current == "$route/$char") {
                app.extras.clearPosition(lessonId)
                nav.back()
            }
        },
    )
}

@Composable
fun WritingSection(app: AppServices, glyph: String, strokes: List<String>) {
    SectionCard {
        Text("Writing practice: $glyph", style = MaterialTheme.typography.titleMedium)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            WritingPad(strokes) {
                val today = app.store.today()
                app.store.update { Rules.addXp(it.copy(written = it.written + glyph), 1, today) }
            }
        }
    }
}

@Composable
fun VocabularyScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    Page("Vocabulary", onBack = { nav.back() }) {
        app.content.categories.forEach { c ->
            val words = app.content.words.filter { it.category == c.id }
            val mastered = words.count { (p.items["v:${it.jp}"]?.box ?: 0) >= Rules.MASTERED_BOX }
            item {
                MenuCard(c.title, "${words.size} words · $mastered mastered", c.emoji, done = "vocab/${c.id}" in p.lessons) {
                    nav.go("vocab/${c.id}")
                }
            }
        }
    }
}

@Composable
fun WordListScreen(app: AppServices, nav: Nav, category: String) {
    val lessonId = "vocab/$category"
    Visit(app, lessonId)
    val title = app.content.categories.firstOrNull { it.id == category }?.title ?: "Words"
    Page(title, onBack = { nav.back() }) {
        item { PracticeButtons(app, nav, lessonId) }
        app.content.words.filter { it.category == category }.forEach { w ->
            item { WordCard(app, w) }
        }
    }
}

@Composable
private fun WordCard(app: AppServices, w: Word) {
    val showRomaji = app.store.progress.showRomaji
    var open by remember(w.jp) { mutableStateOf(false) }
    SectionCard {
        Text(if (w.jp == w.kana) w.jp else "${w.jp}（${w.kana}）", style = MaterialTheme.typography.titleLarge)
        if (showRomaji) Text(w.romaji, color = MaterialTheme.colorScheme.primary)
        Text(w.english)
        TextButton(onClick = { open = !open }) { Text(if (open) "Hide example" else "Example and audio") }
        if (open) {
            SpeakButtons(app.speaker, w.kana)
            HorizontalDivider()
            Text(w.sentence, style = MaterialTheme.typography.titleMedium)
            Text(w.sentenceKana.replace(" ", ""), style = MaterialTheme.typography.bodySmall)
            if (showRomaji) Text(w.sentenceRomaji, style = MaterialTheme.typography.bodySmall)
            Text(w.sentenceEnglish)
            SpeakButtons(app.speaker, w.sentence)
        }
    }
}

@Composable
fun KanjiListScreen(app: AppServices, nav: Nav) {
    Page("Kanji", onBack = { nav.back() }) {
        item { Text("Sets 1–6 are beginner (N5-style) kanji. Sets 7–10 belong to the N4 course.") }
        app.content.kanjiLevels.forEach { level ->
            val set = app.content.kanji.filter { it.level == level }
            item {
                MenuCard(
                    "Set $level · ${set.size} kanji",
                    set.take(8).joinToString(" ") { it.char },
                    set.first().char,
                    done = "kanji/$level" in app.store.progress.lessons,
                ) { nav.go("kanji/$level") }
            }
        }
    }
}

@Composable
fun KanjiSetScreen(app: AppServices, nav: Nav, level: Int) {
    val lessonId = "kanji/$level"
    Visit(app, lessonId)
    Page("Kanji set $level", onBack = { nav.back() }) {
        item { PracticeButtons(app, nav, lessonId) }
        val chars = app.content.kanji.filter { it.level == level }.map { it.char }
        item { ResumeButtons(app, lessonId, chars) { nav.go("kanjiDetail/$it") } }
        app.content.kanji.filter { it.level == level }.forEach { k ->
            item { MenuCard(k.meaning, "${k.onyomi}  ${k.kunyomi.replace("-", "")}", k.char) { nav.go("kanjiDetail/${k.char}") } }
        }
    }
}

@Composable
fun KanjiDetailScreen(app: AppServices, nav: Nav, char: String) {
    val k = app.content.kanji.firstOrNull { it.char == char } ?: return
    val strokes = app.content.strokes[char].orEmpty()
    val showRomaji = app.store.progress.showRomaji
    val lessonId = "kanji/${k.level}"
    val siblings = app.content.kanji.filter { it.level == k.level }.map { it.char }
    Page(char, onBack = { nav.back() }, bottomBar = { CharacterNav(app, nav, "kanjiDetail", lessonId, siblings, char) }) {
        item {
            SectionCard {
                Text(char, fontSize = 72.sp, lineHeight = 88.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text(k.meaning, style = MaterialTheme.typography.headlineSmall)
                Text("On'yomi (音読み): ${k.onyomi.ifEmpty { "none" }}")
                Text("Kun'yomi (訓読み): ${k.kunyomi.ifEmpty { "none" }}")
                if (k.kunyomi.contains('-')) Text("In kun readings, the part after - is written in hiragana.", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            SectionCard {
                Text("Example words", style = MaterialTheme.typography.titleMedium)
                k.words.forEach { w ->
                    Text("${w.jp}（${w.kana}）" + (if (showRomaji) " ${w.romaji}" else "") + " = ${w.english}")
                    SpeakButtons(app.speaker, w.kana)
                }
                HorizontalDivider()
                Text(k.sentence, style = MaterialTheme.typography.titleMedium)
                Text(k.sentenceKana.replace(" ", ""), style = MaterialTheme.typography.bodySmall)
                if (showRomaji) Text(k.sentenceRomaji, style = MaterialTheme.typography.bodySmall)
                Text(k.sentenceEnglish)
                SpeakButtons(app.speaker, k.sentence)
            }
        }
        item {
            SectionCard {
                Text("Stroke order", style = MaterialTheme.typography.titleMedium)
                StrokeOrder(strokes, Modifier.fillMaxWidth())
            }
        }
        item { WritingSection(app, char, strokes) }
    }
}

@Composable
fun GrammarListScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    Page("Grammar", onBack = { nav.back() }) {
        app.course.levels.forEach { level ->
            val list = app.content.grammar.filter { it.level == level }
            val open = app.course.unlocked(level, p)
            item { Text("JLPT $level" + if (open) "" else "  🔒", style = MaterialTheme.typography.titleMedium) }
            list.forEachIndexed { i, g ->
                item {
                    MenuCard(g.title, g.pattern, "${i + 1}", done = "grammar/${g.id}" in p.lessons, enabled = open) {
                        nav.go("grammar/${g.id}")
                    }
                }
            }
        }
    }
}

@Composable
fun GrammarScreen(app: AppServices, nav: Nav, id: String) {
    val g = app.content.grammar.firstOrNull { it.id == id } ?: return
    Visit(app, "grammar/$id")
    val showRomaji = app.store.progress.showRomaji
    Page(g.title, onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(g.pattern, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text(g.explanation)
            }
        }
        g.examples.forEach { e ->
            item {
                SectionCard {
                    Text(e.jp, style = MaterialTheme.typography.titleLarge)
                    Text(e.kana.replace(" ", ""), style = MaterialTheme.typography.bodySmall)
                    if (showRomaji) Text(e.romaji, style = MaterialTheme.typography.bodySmall)
                    Text(e.english)
                    SpeakButtons(app.speaker, e.jp)
                }
            }
        }
        item {
            Button(onClick = { nav.go("session/grammar/$id") }, modifier = Modifier.fillMaxWidth()) {
                Text("Check your understanding")
            }
        }
    }
}

@Composable
fun JlptScreen(app: AppServices, nav: Nav) {
    val p = app.store.progress
    Page("JLPT paths", onBack = { nav.back() }) {
        item {
            Text(
                "Study paths for practice, not the official JLPT syllabus (none is published). " +
                    "N5 and N4 are full courses with grammar, vocabulary, kanji, reading and listening practice. N3–N1 are still short previews of a few grammar points each.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        app.course.levels.forEachIndexed { i, level ->
            val open = app.course.unlocked(level, p)
            val lessons = app.course.lessonsFor(level)
            item {
                SectionCard {
                    val kind = when (level) {
                        "N5" -> "main course"
                        "N4" -> "course"
                        else -> "preview"
                    }
                    Text("$level · $kind · ${lessons.size} lessons" + if (open) "" else " 🔒", style = MaterialTheme.typography.titleLarge)
                    ProgressBar(app.course.completion(level, p))
                    if (!open) Text("Complete 70% of ${app.course.levels[i - 1]} to unlock, or place into it with the placement test.", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (open) {
                lessons.forEach { l ->
                    item { MenuCard(l.title, level, "📖", done = l.id in p.lessons) { nav.go(l.id) } }
                }
            }
        }
    }
}

@Composable
fun ListeningScreen(app: AppServices, nav: Nav) {
    var shown by remember { mutableStateOf<String?>(null) }
    Page("Listening", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(
                    "Audio comes from your phone's synthetic text-to-speech voice. It is not a native speaker recording.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (app.speaker.status.name == "UNAVAILABLE") VoiceMissing(app.speaker)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { nav.go("session/sentences/words") }) { Text("Sentence quiz") }
                    OutlinedButton(onClick = { nav.go("session/listening/words") }) { Text("Word quiz") }
                    OutlinedButton(onClick = { nav.go("session/listening/hiragana") }) { Text("Kana quiz") }
                }
            }
        }
        item { Text("Listen and repeat", style = MaterialTheme.typography.titleMedium) }
        app.content.words.forEach { w ->
            item {
                SectionCard {
                    Text("🎧 " + if (shown == w.jp) w.sentence else "Tap Play, then repeat aloud")
                    if (shown == w.jp) Text(w.sentenceEnglish, style = MaterialTheme.typography.bodySmall)
                    SpeakButtons(app.speaker, w.sentence)
                    TextButton(onClick = { shown = if (shown == w.jp) null else w.jp }) {
                        Text(if (shown == w.jp) "Hide text" else "Show text")
                    }
                }
            }
        }
    }
}
