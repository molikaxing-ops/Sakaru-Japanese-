@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.audio.Speaker
import com.sakura.japanese.data.Convo
import com.sakura.japanese.data.ConvoOption
import com.sakura.japanese.data.ConvoStep
import com.sakura.japanese.data.NoteEntry
import com.sakura.japanese.data.Rules

private val groupTitles = mapOf(
    "intro" to "Introducing yourself",
    "friends" to "Meeting friends",
    "food" to "Ordering food",
    "shop" to "Shopping",
    "dir" to "Asking for directions",
    "transit" to "Public transport",
    "hotel" to "Hotel check-in",
    "school" to "At school",
)

@Composable
fun ConversationListScreen(app: AppServices, nav: Nav) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    val level = if (advanced) "advanced" else "beginner"
    val list = app.more.conversations.filter { it.level == level }
    val done = app.p2.state.convos
    Page("Conversations", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text(
                    "Practise real situations. Sakura-sensei says a line, you choose what to answer. A wrong answer is explained and you can try again. Everything works offline.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !advanced, onClick = { advanced = false }, label = { Text("Beginner") })
                    FilterChip(selected = advanced, onClick = { advanced = true }, label = { Text("Advanced") })
                }
                Text(
                    if (advanced) "Advanced: polite and formal Japanese, with kanji. Romaji and English help start hidden."
                    else "Beginner: short, simple sentences. Romaji and English help are shown.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        list.forEach { c ->
            item {
                MenuCard(
                    c.title,
                    "${c.replyCount} replies" + if (c.id in done) " · completed" else "",
                    c.emoji,
                    done = c.id in done,
                ) { nav.go("convo/${c.id}") }
            }
        }
        item {
            Text("Every Japan Journey destination also has its own conversation challenge.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A conversation played from the Conversations list: records progress when it is finished. */
@Composable
fun ConversationRoute(app: AppServices, nav: Nav, id: String) {
    val convo = app.more.conversation(id)
    if (convo == null) {
        Page("Conversations", onBack = { nav.back() }) { item { Text("This conversation does not exist.") } }
        return
    }
    var round by remember { mutableIntStateOf(0) }
    key(round) {
        ConversationPlayer(
            app = app,
            convo = convo,
            onClose = { nav.back() },
            passMistakes = Int.MAX_VALUE,
            onFinished = { mistakes ->
                val first = convo.id !in app.p2.state.convos
                app.p2.update { it.copy(convos = it.convos + convo.id) }
                if (first) app.store.update { Rules.addXp(it, 10, app.store.today()) }
                if (convo.level == "advanced" && mistakes == 0) app.p2.bump("convo_adv_perfect")
            },
            onRestart = { round++ },
        )
    }
}

private fun compact(kana: String) = kana.replace(" ", "")

private fun noteForReply(convo: Convo, stepIndex: Int, npc: ConvoStep.Npc?, options: List<ConvoOption>): NoteEntry {
    val right = options.first { it.correct }
    val prompt = (if (npc != null) "“${npc.jp}”\n${npc.english}\n\n" else "") + "What do you say?"
    return NoteEntry(
        id = "p2:c:${convo.id}:$stepIndex",
        kind = "c",
        prompt = prompt,
        answer = right.jp,
        options = options.map { it.jp },
        why = right.feedback,
        speak = compact(right.kana),
        source = "Conversation: ${convo.title}",
        wrong = 1,
    )
}

/**
 * Plays a scripted conversation. [onFinished] receives the number of replies that were wrong at
 * least once. [passMistakes] is only used to word the closing message.
 */
@Composable
fun ConversationPlayer(
    app: AppServices,
    convo: Convo,
    onClose: () -> Unit,
    passMistakes: Int,
    onFinished: (Int) -> Unit,
    onRestart: () -> Unit,
    /** Who the other person is called. The travel missions use the name of the place. */
    npcName: String = "Sakura-sensei 🌸",
    /** Shows an "Ask Sakura for a hint" button on replies that have a hint (travel missions). */
    showHints: Boolean = false,
    onHintUsed: () -> Unit = {},
    /** Extra content in the closing card, such as the stars of a travel mission. */
    finishExtra: (@Composable ColumnScope.(Int) -> Unit)? = null,
) {
    val steps = convo.steps
    val advanced = convo.level == "advanced"
    var showRomaji by rememberSaveable { mutableStateOf(!advanced) }
    var showEnglish by rememberSaveable { mutableStateOf(!advanced) }

    fun lastVisible(from: Int): Int {
        var i = from
        while (i < steps.lastIndex && steps[i] !is ConvoStep.Reply) i++
        return i
    }

    var visibleUntil by remember { mutableIntStateOf(lastVisible(0)) }
    var finished by remember { mutableStateOf(steps.isNotEmpty() && steps[lastVisible(0)] !is ConvoStep.Reply) }
    val answered = remember { mutableStateMapOf<Int, ConvoOption>() }
    val wrongPicks = remember { mutableStateMapOf<Int, Set<String>>() }
    val mistakeSteps = remember { mutableStateListOf<Int>() }
    val scroll = rememberScrollState()

    LaunchedEffect(finished) { if (finished) onFinished(mistakeSteps.size) }
    LaunchedEffect(visibleUntil, answered.size, finished, wrongPicks.size) {
        withFrameNanos { }
        scroll.animateScrollTo(scroll.maxValue)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onClose) { Text("✕ Close") }
            Text("${convo.emoji} ${convo.title}", style = MaterialTheme.typography.titleMedium)
        }
        SectionCard {
            Text(convo.setup, style = MaterialTheme.typography.bodyMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = showRomaji, onClick = { showRomaji = !showRomaji }, label = { Text("Romaji") })
                FilterChip(selected = showEnglish, onClick = { showEnglish = !showEnglish }, label = { Text("English") })
            }
            if (app.speaker.status == Speaker.Status.UNAVAILABLE) VoiceMissing(app.speaker)
            Text("Voice: phone text-to-speech (synthetic), unless you imported recordings.", style = MaterialTheme.typography.labelSmall)
        }

        for (i in 0..visibleUntil) {
            when (val step = steps[i]) {
                is ConvoStep.Narration -> Text(
                    step.text,
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                is ConvoStep.Npc -> Bubble(
                    app, step.jp, step.kana, step.romaji, step.english, showRomaji, showEnglish,
                    mine = false, tint = MaterialTheme.colorScheme.surfaceVariant, name = npcName,
                )
                is ConvoStep.Reply -> {
                    val picked = answered[i]
                    if (picked != null) {
                        Bubble(
                            app, picked.jp, picked.kana, picked.romaji, picked.english, showRomaji, showEnglish,
                            mine = true, tint = MaterialTheme.colorScheme.primaryContainer, name = npcName,
                        )
                        if (i == visibleUntil && !finished) {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("⭕ " + picked.feedback)
                                }
                            }
                            Button(
                                onClick = {
                                    val next = i + 1
                                    if (next >= steps.size) {
                                        finished = true
                                    } else {
                                        visibleUntil = lastVisible(next)
                                        if (steps[visibleUntil] !is ConvoStep.Reply) finished = true
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (i == steps.lastIndex) "Finish" else "Continue") }
                        }
                    } else {
                        val npc = steps.take(i).lastOrNull { it is ConvoStep.Npc } as? ConvoStep.Npc
                        ReplyChoices(
                            app = app,
                            options = step.options,
                            wrong = wrongPicks[i] ?: emptySet(),
                            showRomaji = showRomaji,
                            showEnglish = showEnglish,
                            hint = if (showHints) step.hint else "",
                            onHintUsed = onHintUsed,
                            onPick = { option ->
                                if (option.correct) {
                                    answered[i] = option
                                    app.store.update { Rules.addXp(it, 2, app.store.today()) }
                                } else {
                                    wrongPicks[i] = (wrongPicks[i] ?: emptySet()) + option.jp
                                    if (i !in mistakeSteps) {
                                        mistakeSteps.add(i)
                                        app.p2.addNote(noteForReply(convo, i, npc, step.options))
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }

        if (finished) {
            SectionCard {
                val total = convo.replyCount
                val clean = total - mistakeSteps.size
                Text("🌸 会話 かんりょう！ Conversation complete", style = MaterialTheme.typography.titleLarge)
                Text("$clean of $total replies right on the first try.")
                if (mistakeSteps.isNotEmpty()) Text("The replies you missed are in your mistake notebook.", style = MaterialTheme.typography.bodySmall)
                finishExtra?.invoke(this, mistakeSteps.size)
                if (passMistakes != Int.MAX_VALUE) {
                    if (mistakeSteps.size <= passMistakes) Text("✅ Challenge complete!")
                    else Text("To pass this challenge, get at most $passMistakes reply wrong. Try once more!")
                }
                Button(onClick = onRestart, modifier = Modifier.fillMaxWidth()) { Text("Play again") }
                OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done") }
            }
        }
    }
}

@Composable
private fun Bubble(
    app: AppServices,
    jp: String,
    kana: String,
    romaji: String,
    english: String,
    showRomaji: Boolean,
    showEnglish: Boolean,
    mine: Boolean,
    tint: androidx.compose.ui.graphics.Color,
    name: String = "Sakura-sensei 🌸",
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = tint,
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (mine) 18.dp else 4.dp, bottomEnd = if (mine) 4.dp else 18.dp,
            ),
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (mine) "You" else name, style = MaterialTheme.typography.labelSmall)
                Text(jp, style = MaterialTheme.typography.titleMedium)
                if (jp != compact(kana) && showRomaji) Text(kana, style = MaterialTheme.typography.bodyMedium)
                if (showRomaji) Text(romaji, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (showEnglish) Text(english, style = MaterialTheme.typography.bodySmall)
                if (app.speaker.status == Speaker.Status.READY) {
                    Row {
                        TextButton(onClick = { app.speaker.speak(compact(kana)) }) { Text("🔊") }
                        TextButton(onClick = { app.speaker.speak(compact(kana), slow = true) }) { Text("🐢") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplyChoices(
    app: AppServices,
    options: List<ConvoOption>,
    wrong: Set<String>,
    showRomaji: Boolean,
    showEnglish: Boolean,
    hint: String = "",
    onHintUsed: () -> Unit = {},
    onPick: (ConvoOption) -> Unit,
) {
    Text("Your reply — choose one:", style = MaterialTheme.typography.labelLarge)
    if (hint.isNotEmpty()) {
        var hintShown by remember(hint) { mutableStateOf(false) }
        if (hintShown) {
            SakuraHint(app, hint)
        } else {
            OutlinedButton(onClick = { hintShown = true; onHintUsed() }) { Text("💡 Ask Sakura for a hint") }
        }
    }
    options.forEach { o ->
        val bad = o.jp in wrong
        Card(
            onClick = { if (!bad) onPick(o) },
            enabled = !bad,
            colors = CardDefaults.cardColors(
                containerColor = if (bad) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.errorContainer,
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(o.jp, style = MaterialTheme.typography.titleMedium)
                if (showRomaji) Text(o.romaji, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                if (showEnglish) Text(o.english, style = MaterialTheme.typography.bodySmall)
                if (bad) Text("❌ " + o.feedback, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (app.speaker.status == Speaker.Status.READY) {
        Text("Tip: tap 🔊 on any line above to hear it.", style = MaterialTheme.typography.labelSmall)
    }
}
