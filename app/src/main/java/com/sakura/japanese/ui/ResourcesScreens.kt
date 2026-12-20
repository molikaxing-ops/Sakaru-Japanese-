@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.audio.Speaker
import com.sakura.japanese.reminder.ReminderSettings
import com.sakura.japanese.reminder.Reminders

/** Settings for the optional daily study reminder. */
@Composable
fun RemindersScreen(app: AppServices, nav: Nav) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(Reminders.load(context)) }
    var allowed by remember { mutableStateOf(Reminders.notificationsAllowed(context)) }
    var message by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted || Reminders.notificationsAllowed(context)
        if (!allowed) message = "Notifications are blocked. You can allow them in the phone's app settings."
    }
    fun change(next: ReminderSettings) {
        settings = next
        Reminders.save(context, next)
        Reminders.apply(context, next)
    }

    Page("Study reminder", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("A daily notification to remind you to study. It is made on your phone: no internet, no account, nothing is sent anywhere. If you already studied that day, no reminder appears.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind me every day", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { on ->
                            message = ""
                            if (on && Build.VERSION.SDK_INT >= 33 && !allowed) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            change(settings.copy(enabled = on))
                        },
                    )
                }
                if (settings.enabled && !allowed) {
                    Text("Notifications are not allowed for this app yet, so nothing will be shown.", color = MaterialTheme.colorScheme.error)
                    if (Build.VERSION.SDK_INT >= 33) {
                        Button(onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow notifications") }
                    }
                }
                if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            SectionCard {
                Text("Time: %02d:%02d".format(settings.hour, settings.minute), style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { change(settings.copy(hour = (settings.hour + 23) % 24)) }) { Text("Hour −") }
                    OutlinedButton(onClick = { change(settings.copy(hour = (settings.hour + 1) % 24)) }) { Text("Hour +") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        FilterChip(settings.minute == m, { change(settings.copy(minute = m)) }, label = { Text("%02d".format(m)) })
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (allowed) {
                            Reminders.show(context, force = true)
                            message = "A test notification was sent."
                        } else {
                            message = "Allow notifications first."
                        }
                    },
                ) { Text("Send a test notification") }
            }
        }
        item {
            Text(
                "Android decides the exact delivery time to save battery, so a reminder can arrive a few minutes late. " +
                    "Some phone makers also stop apps from running in the background; if the reminder never appears, check the battery settings for this app.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** What works offline: bundled content, the voice, and optional audio packs. */
@Composable
fun OfflineResourcesScreen(app: AppServices, nav: Nav) {
    val c = app.content
    @Suppress("UNUSED_VARIABLE") val touch = app.audio.version
    Page("Offline resources", onBack = { nav.back() }) {
        item {
            SectionCard {
                Text("Everything works offline", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Sakura Japanese has no internet permission. Nothing is downloaded and there is no download manager. " +
                        "The only optional extras are files you import yourself.",
                )
            }
        }
        item { Text("Bundled in the app ✅", style = MaterialTheme.typography.titleMedium) }
        val bundled = listOf(
            "Kana (hiragana and katakana)" to "${c.kana.size} characters with stroke order",
            "Vocabulary" to "${c.words.size} words in ${c.categories.size} topics",
            "Kanji" to "${c.kanji.size} kanji with stroke order",
            "Grammar lessons" to "${c.grammar.size} lessons (N5 ${c.grammar.count { it.level == "N5" }}, N4 ${c.grammar.count { it.level == "N4" }}, N3–N1 previews ${c.grammar.count { it.level !in listOf("N5", "N4") }})",
            "Reading and listening" to "${app.study.readings.size} texts and ${app.study.dialogues.size} dialogues",
            "Conversations" to "${app.more.conversations.size} scripted situations",
            "Japan Journey" to "${app.more.destinations.size} destinations with the offline map",
            "Dictionary" to "${c.dictionary.size} common words from JMdict",
        )
        bundled.forEach { (title, detail) -> item { SectionCard { Text(title, style = MaterialTheme.typography.titleSmall); Text(detail, style = MaterialTheme.typography.bodySmall) } } }

        item { Text("Voice", style = MaterialTheme.typography.titleMedium) }
        item {
            SectionCard {
                when (app.speaker.status) {
                    Speaker.Status.READY -> Text("🤖 A Japanese text-to-speech voice is available on this phone.")
                    Speaker.Status.LOADING -> Text("Checking for a Japanese voice…")
                    Speaker.Status.UNAVAILABLE -> VoiceMissing(app.speaker)
                }
                Text(
                    "The voice belongs to your phone's text-to-speech engine, not to this app. The app prefers a voice that is already stored on the phone, " +
                        "but it cannot promise that your engine never uses the network. Install the Japanese voice data in the phone's text-to-speech settings to be sure.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (app.speaker.status != Speaker.Status.LOADING) {
                    OutlinedButton(onClick = { app.speaker.installVoice() }) { Text("Open voice data settings") }
                }
            }
        }
        item { Text("Recorded audio (optional)", style = MaterialTheme.typography.titleMedium) }
        item {
            val n = app.audio.installedCount()
            MenuCard(
                if (n == 0) "No recordings imported" else "🎙 $n recordings imported",
                "The app ships no native-speaker recordings. Import a ZIP you are allowed to use.",
                "🎙",
            ) { nav.go("audio") }
        }
        item {
            Text(
                "Spoken lines are labelled 🎙 when a recording is played and 🤖 when the synthetic voice is used.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
