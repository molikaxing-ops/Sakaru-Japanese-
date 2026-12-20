package com.sakura.japanese

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import com.sakura.japanese.audio.AudioLibrary
import com.sakura.japanese.audio.Speaker
import com.sakura.japanese.data.Content
import com.sakura.japanese.data.Course
import com.sakura.japanese.data.ExtrasStore
import com.sakura.japanese.data.Phase2Content
import com.sakura.japanese.data.Phase2Exercises
import com.sakura.japanese.data.Phase2Store
import com.sakura.japanese.data.ProgressStore
import com.sakura.japanese.data.QuizFactory
import com.sakura.japanese.data.StudyContent
import com.sakura.japanese.ui.AppRoot
import com.sakura.japanese.ui.SakuraTheme

/** The services every screen needs. */
class AppServices(
    val content: Content,
    val course: Course,
    val quiz: QuizFactory,
    val store: ProgressStore,
    val speaker: Speaker,
    val extras: ExtrasStore,
    val p2: Phase2Store,
    val more: Phase2Content,
    val exercises: Phase2Exercises,
    val audio: AudioLibrary,
    val study: StudyContent,
)

class MainActivity : ComponentActivity() {
    private lateinit var speaker: Speaker
    private lateinit var audio: AudioLibrary

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = Content { name ->
            assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readLines() }
        }
        speaker = Speaker(applicationContext)
        audio = AudioLibrary(applicationContext, speaker)
        val more = Phase2Content { name ->
            assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readLines() }
        }
        val p2 = Phase2Store(this)
        val services = AppServices(
            content,
            Course(content, allUnlocked = BuildConfig.ALL_UNLOCKED, latched = { p2.state.latchedLevels }),
            QuizFactory(content),
            ProgressStore(this),
            speaker,
            ExtrasStore(this),
            p2,
            more,
            Phase2Exercises(content, more),
            audio,
            StudyContent { name -> assets.open(name).bufferedReader(Charsets.UTF_8).use { it.readLines() } },
        )
        // Levels earned so far stay open even though lessons were added in version 2.5.
        p2.latch(services.course.levelsToLatch(services.store.progress))

        setContent {
            val dark = when (services.store.progress.themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            SakuraTheme(dark) { AppRoot(services) }
        }
    }

    override fun onDestroy() {
        audio.shutdown()
        speaker.shutdown()
        super.onDestroy()
    }
}
