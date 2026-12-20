package com.sakura.japanese.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sakura.japanese.AppServices

/** Previous and Next controls, pinned under a character page. Nothing advances on its own. */
@Composable
fun LessonNavBar(index: Int, total: Int, onPrevious: () -> Unit, onNext: () -> Unit, onFinish: () -> Unit) {
    val last = index == total - 1
    Surface(tonalElevation = 3.dp) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Character ${index + 1} of $total", style = MaterialTheme.typography.labelLarge)
            ProgressBar((index + 1f) / total)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onPrevious, enabled = index > 0, modifier = Modifier.weight(1f)) {
                    Text("← Previous")
                }
                Button(onClick = { if (last) onFinish() else onNext() }, modifier = Modifier.weight(1f)) {
                    Text(if (last) "Finish ✓" else "Next →")
                }
            }
        }
    }
}

/** Starts a lesson, or continues it from the character the learner last viewed. */
@Composable
fun ResumeButtons(app: AppServices, lessonId: String, chars: List<String>, onOpen: (String) -> Unit) {
    val index = app.extras.position(lessonId)?.let { chars.indexOf(it) } ?: -1
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Button(onClick = { onOpen(chars[maxOf(index, 0)]) }, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (index > 0) "Continue: ${chars[index]} (character ${index + 1} of ${chars.size})"
                else "Start learning: character 1 of ${chars.size}",
            )
        }
        if (index > 0) {
            TextButton(onClick = { onOpen(chars.first()) }) { Text("Start from the beginning") }
        }
    }
}
