@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sakura.japanese.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.sakura.japanese.AppServices
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp

/** A small back stack of route strings such as "kana/H/basic". */
class Nav(private val stack: SnapshotStateList<String>) {
    val current: String get() = stack.last()
    val tab: String get() = stack.first()
    val canGoBack: Boolean get() = stack.size > 1 || stack.first() != "home"

    fun go(route: String) {
        if (route != current) stack.add(route)
    }

    fun replace(route: String) {
        stack[stack.lastIndex] = route
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex) else selectTab("home")
    }

    fun selectTab(route: String) {
        stack.clear()
        stack.add(route)
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("learn", "Learn", Icons.Filled.Menu),
    Tab("practice", "Practice", Icons.Filled.Create),
    Tab("dictionary", "Dictionary", Icons.Filled.Search),
    Tab("profile", "Profile", Icons.Filled.Person),
)

@Composable
fun AppRoot(app: AppServices) {
    val stack = rememberSaveable(
        saver = listSaver<SnapshotStateList<String>, String>(
            save = { it.toList() },
            restore = { it.toMutableStateList() },
        ),
    ) { listOf("home").toMutableStateList() }
    val nav = remember(stack) { Nav(stack) }
    val holder = rememberSaveableStateHolder()

    BackHandler(enabled = nav.canGoBack) { nav.back() }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = nav.tab == tab.route,
                        onClick = { nav.selectTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Nothing is drawn here for the default theme.
            sceneryById(app.extras.scenery).art?.let { SceneryBackground(it, Modifier.matchParentSize()) }
            Crossfade(targetState = nav.current, label = "screen") { route ->
                // Cap the width so lines stay readable on tablets.
                Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                    holder.SaveableStateProvider(route) { Screen(app, nav, route) }
                }
            }
        }
    }
}

@Composable
private fun Screen(app: AppServices, nav: Nav, route: String) {
    val part = route.split('/')
    when (part[0]) {
        "home" -> HomeScreen(app, nav)
        "learn" -> LearnScreen(app, nav)
        "practice" -> PracticeScreen(app, nav)
        "dictionary" -> DictionaryScreen(app, nav)
        "profile" -> ProfileScreen(app, nav)
        "kana" -> KanaScreen(app, nav, part[1], part.getOrElse(2) { "basic" })
        "char" -> CharacterScreen(app, nav, part[1])
        "vocabulary" -> VocabularyScreen(app, nav)
        "vocab" -> WordListScreen(app, nav, part[1])
        "kanjiList" -> KanjiListScreen(app, nav)
        "kanji" -> KanjiSetScreen(app, nav, part[1].toInt())
        "kanjiDetail" -> KanjiDetailScreen(app, nav, part[1])
        "grammarList" -> GrammarListScreen(app, nav)
        "grammar" -> GrammarScreen(app, nav, part[1])
        "jlpt" -> JlptScreen(app, nav)
        "themes" -> ThemeScreen(app, nav)
        "listening" -> ListeningScreen(app, nav)
        "flashcards" -> FlashcardScreen(app, nav, route.substringAfter('/'))
        "session" -> SessionScreen(app, nav, part[1], part.drop(2).joinToString("/"))
        else -> if (isPhase2Route(part[0])) Phase2Screen(app, nav, route) else HomeScreen(app, nav)
    }
}
