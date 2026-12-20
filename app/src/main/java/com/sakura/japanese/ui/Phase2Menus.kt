package com.sakura.japanese.ui

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices
import com.sakura.japanese.BuildConfig
import com.sakura.japanese.data.Phase2Rules
import com.sakura.japanese.data.TravelRules

/** First path segments of every screen added in Phase 2. */
private val phase2Routes = setOf(
    "journey", "destination", "challenge", "map", "conversations", "convo", "daily", "gpractice",
    "handwriting", "typing", "smartcards", "audio", "notebook", "bookmarks", "calendar",
    "placement", "goals", "stats", "achievements", "mascot", "reading", "dialogues", "smart", "mock", "reminders", "offline",
    "missions", "mission", "album",
)

fun isPhase2Route(first: String) = first in phase2Routes

/** Screens added in Phase 2. Called from the main router for routes it does not know. */
@Composable
fun Phase2Screen(app: AppServices, nav: Nav, route: String) {
    val part = route.split('/')
    when (part[0]) {
        "journey" -> JourneyScreen(app, nav)
        "destination" -> DestinationScreen(app, nav, part.getOrElse(1) { "" })
        "challenge" -> ChallengeScreen(app, nav, part.getOrElse(1) { "" }, part.getOrElse(2) { "" })
        "map" -> MapScreen(app, nav)
        "conversations" -> ConversationListScreen(app, nav)
        "convo" -> ConversationRoute(app, nav, part.getOrElse(1) { "" })
        "daily" -> if (part.getOrNull(1) == "quiz") DailyQuizScreen(app, nav) else DailyScreen(app, nav)
        "gpractice" -> if (part.size > 1) GrammarPracticeRound(app, nav, part[1]) else GrammarPracticeMenu(app, nav)
        "handwriting" -> HandwritingScreen(app, nav)
        "typing" -> KeyboardScreen(app, nav)
        "smartcards" -> SmartFlashcardsScreen(app, nav)
        "audio" -> AudioScreen(app, nav, part.drop(1).joinToString("/"))
        "notebook" -> if (part.getOrNull(1) == "practice") NotebookPractice(app, nav) else NotebookScreen(app, nav)
        "bookmarks" -> BookmarksScreen(app, nav)
        "calendar" -> CalendarScreen(app, nav)
        "placement" -> PlacementScreen(app, nav)
        "goals" -> GoalsScreen(app, nav)
        "stats" -> StatsScreen(app, nav)
        "achievements" -> AchievementsScreen(app, nav)
        "mascot" -> MascotSettingsScreen(app, nav)
        "smart" -> if (part.getOrNull(1) == "revision") RevisionScreen(app, nav) else SmartStudyScreen(app, nav)
        "mock" -> if (part.size > 1) MockRunnerScreen(app, nav, part[1]) else MockMenuScreen(app, nav)
        "reminders" -> RemindersScreen(app, nav)
        "offline" -> OfflineResourcesScreen(app, nav)
        "reading" -> if (part.size > 1) ReadingScreen(app, nav, part[1]) else StudyListScreen(app, nav, "r")
        "missions" -> MissionListScreen(app, nav)
        "mission" -> MissionScreen(app, nav, part.getOrElse(1) { "" })
        "album" -> AlbumScreen(app, nav)
        "dialogues" -> if (part.size > 1) DialogueScreen(app, nav, part[1]) else StudyListScreen(app, nav, "l")
        else -> HomeScreen(app, nav)
    }
}

/** Extra entries at the end of the Learn tab. */
fun LazyListScope.phase2LearnItems(app: AppServices, nav: Nav) {
    val dests = app.more.destinations
    val finished = dests.count { Phase2Rules.completed(app.p2.state, it.id) }
    item { Text("Japan adventure", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
    item { MenuCard("Japan Journey", "$finished of ${dests.size} destinations completed", "🗾") { nav.go("journey") } }
    item { MenuCard("Explorer map", "Tap places, follow the route, earn points", "🧭") { nav.go("map") } }
    item {
        val ids = dests.map { it.id }
        MenuCard("Travel missions", "${TravelRules.missionsDone(app.p2.state, ids)} of ${dests.size} finished · tickets, hotels, food, directions", "🎒") { nav.go("missions") }
    }
    item {
        val ids = dests.map { it.id }
        MenuCard("Travel album", "${TravelRules.totalMemoriesFound(app.p2.state, ids)} of ${dests.size * TravelRules.TRIGGERS.size} memories collected", "📸") { nav.go("album") }
    }
    item { MenuCard("Conversations", "Practise real situations, beginner and advanced", "💬") { nav.go("conversations") } }
    item { MenuCard("Daily Japanese", "Word, phrase, kanji, grammar, culture and a mini quiz", "🌅") { nav.go("daily") } }
    item { MenuCard("Grammar practice", "Particles, verbs, adjectives, questions and more", "✏️") { nav.go("gpractice") } }
    item { MenuCard("Offline audio", "Listen to kana, words, phrases and conversations", "🔊") { nav.go("audio") } }
    item { MenuCard("Smart study", "Today's plan, weak topics and mastery", "🧭") { nav.go("smart") } }
    item { MenuCard("Mock exams", "Timed N5 and N4 practice exams", "📝") { nav.go("mock") } }
    item { MenuCard("Reading practice", "${app.study.readings.size} short texts with questions (N5 and N4)", "📖") { nav.go("reading") } }
    item { MenuCard("Listening practice", "${app.study.dialogues.size} dialogues with questions (N5 and N4)", "🎧") { nav.go("dialogues") } }
}

/** Extra entries at the end of the Practice tab. */
fun LazyListScope.phase2PracticeItems(app: AppServices, nav: Nav) {
    item { Text("More ways to practise", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
    item { MenuCard("Smart flashcards", "Spaced repetition: missed words come back sooner", "🧠") { nav.go("smartcards") } }
    item { MenuCard("Handwriting", "Write kana and kanji with your finger", "✍️") { nav.go("handwriting") } }
    item { MenuCard("Typing practice", "Type kana, words and sentences from romaji", "⌨️") { nav.go("typing") } }
    item { MenuCard("Grammar practice", "Short exercises with explanations", "📝") { nav.go("gpractice") } }
    item { MenuCard("Conversations", "Choose your replies", "🗣️") { nav.go("conversations") } }
    item { MenuCard("Mistake notebook", "${app.p2.state.notebook.size} saved with explanations", "📒") { nav.go("notebook") } }
    item { MenuCard("Bookmarked words", "${app.p2.state.bookmarks.size} bookmarked", "★") { nav.go("bookmarks") } }
    item { MenuCard("Placement test", "Find a good place to start", "🎯") { nav.go("placement") } }
}

/** Extra entries on the Profile tab, shown between the badges and the settings. */
fun LazyListScope.phase2ProfileItems(app: AppServices, nav: Nav) {
    val list = Phase2Rules.achievements(app.store.progress, app.p2.state, app.more.destinations)
    item { Text("Phase 2 tools", style = MaterialTheme.typography.titleMedium) }
    item { MenuCard("New achievements", "${list.count { it.earned }} of ${list.size} earned", "🏆") { nav.go("achievements") } }
    item { MenuCard("Progress statistics", "XP, accuracy, review boxes and more", "📊") { nav.go("stats") } }
    item { MenuCard("Learning calendar", "See the days you practised", "📅") { nav.go("calendar") } }
    item { MenuCard("Daily goal", "Currently ${app.store.progress.dailyGoal} XP", "🎯") { nav.go("goals") } }
    item { MenuCard("Smart study", "Plan, weak topics, mastery dashboard", "🧭") { nav.go("smart") } }
    item { MenuCard("Study reminder", "A daily notification, made on your phone", "⏰") { nav.go("reminders") } }
    item { MenuCard("Offline resources", "What is bundled, voice and audio packs", "📦") { nav.go("offline") } }
    item { MenuCard("Sakura-chan settings", "Mascot, messages, animations", "🌸") { nav.go("mascot") } }
}

/** Mascot and a short summary of the day, shown at the top of Home. */
fun LazyListScope.phase2HomeItems(app: AppServices, nav: Nav) {
    item { MascotCard(app) }
    item {
        val day = app.store.today()
        val done = app.p2.state.dailyDone[day]?.size ?: 0
        val dests = app.more.destinations
        val nextStop = dests.withIndex().firstOrNull { (i, d) ->
            !Phase2Rules.completed(app.p2.state, d.id) &&
                Phase2Rules.unlocked(i, dests, app.p2.state, BuildConfig.ALL_UNLOCKED)
        }?.value
        SectionCard {
            Text("Today's adventure", style = MaterialTheme.typography.titleMedium)
            Text("Daily Japanese: $done of ${Phase2Rules.DAILY_ACTIVITIES.size} done", style = MaterialTheme.typography.bodyMedium)
            ProgressBar(done.toFloat() / Phase2Rules.DAILY_ACTIVITIES.size)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { nav.go("daily") }) { Text("Daily Japanese") }
                if (nextStop != null) {
                    OutlinedButton(onClick = { nav.go("destination/${nextStop.id}") }) { Text("${nextStop.emoji} ${nextStop.name}") }
                } else {
                    OutlinedButton(onClick = { nav.go("map") }) { Text("🧭 Map") }
                }
            }
        }
    }
}
