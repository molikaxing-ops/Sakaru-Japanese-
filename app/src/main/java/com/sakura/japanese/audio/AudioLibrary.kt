package com.sakura.japanese.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Optional recordings of real voices. The app ships none: it has no network access, so a pack is
 * a ZIP file the learner brings, with one audio file per text, named after the text
 * (for example あ.mp3 or ありがとうございます.ogg). Anything without a recording is spoken by the
 * phone's synthetic text-to-speech voice.
 */
class AudioLibrary(private val context: Context, private val speaker: Speaker) {
    private val dir = File(context.filesDir, "audio")
    /** Licence, readme and credits files found in imported packs, kept so the learner can read them. */
    private val infoDir = File(context.filesDir, "audio_info")
    private var player: MediaPlayer? = null

    /** Changes whenever the pack changes, so screens showing recording counts refresh. */
    var version by mutableIntStateOf(0)
        private set

    init {
        // Lets every Speak button in the app use a recording when one exists.
        speaker.recordingPlayer = { text -> playRecording(text) }
        speaker.hasRecording = { text -> hasRecording(text) }
    }

    private fun fileFor(text: String): File? {
        val name = safeName(text)
        if (name.isEmpty() || !dir.isDirectory) return null
        return EXTENSIONS.map { File(dir, "$name.$it") }.firstOrNull { it.isFile }
    }

    fun hasRecording(text: String): Boolean = fileFor(text) != null

    fun installedCount(): Int {
        @Suppress("UNUSED_VARIABLE") val touch = version
        return dir.listFiles()?.count { it.extension.lowercase() in EXTENSIONS } ?: 0
    }

    /** Plays a recording when there is one, otherwise the synthetic voice. */
    fun play(text: String, slow: Boolean = false) {
        if (!playRecording(text)) speaker.speakSynthetic(text, slow)
    }

    private fun playRecording(text: String): Boolean {
        val file = fileFor(text) ?: return false
        player?.release()
        player = null
        var p: MediaPlayer? = null
        return runCatching {
            p = MediaPlayer()
            p!!.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            p!!.setDataSource(file.absolutePath)
            p!!.setOnCompletionListener { it.release(); if (player === it) player = null }
            p!!.prepare()
            p!!.start()
            player = p
            true
        }.getOrElse {
            p?.release()
            player = null
            false
        }
    }

    /** Copies the audio files of a ZIP into the app. Returns how many files were added. */
    fun importPack(uri: Uri): Int {
        dir.mkdirs()
        var added = 0
        var bytes = 0L
        var infoSaved = 0
        val stamp = System.currentTimeMillis()
        try {
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    // Only the file name is used, so a ZIP cannot write outside the audio folder.
                    val name = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext !in EXTENSIONS) {
                        if (infoSaved < MAX_INFO && isInfoFile(name, ext)) {
                            saveInfo(zip, name, "${stamp}_$infoSaved")
                            infoSaved++
                        }
                        continue
                    }
                    if (added >= MAX_FILES) continue
                    val safe = safeName(name.substringBeforeLast('.'))
                    if (safe.isEmpty()) continue
                    val target = File(dir, "$safe.$ext")
                    var size = 0L
                    target.outputStream().use { out ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val n = zip.read(buffer)
                            if (n < 0) break
                            size += n
                            bytes += n
                            if (bytes > MAX_BYTES) throw IllegalStateException("The pack is too large")
                            out.write(buffer, 0, n)
                        }
                    }
                    if (size > 0) added++ else target.delete()
                }
            }
        }
        } finally {
            version++
        }
        return added
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
        infoDir.listFiles()?.forEach { it.delete() }
        version++
    }

    private fun isInfoFile(name: String, ext: String): Boolean {
        if (ext !in listOf("txt", "md", "")) return false
        val lower = name.lowercase()
        return INFO_NAMES.any { lower.startsWith(it) }
    }

    /** Stores the start of a text file from the pack. Reads at most [MAX_INFO_BYTES] bytes. */
    private fun saveInfo(zip: ZipInputStream, name: String, prefix: String) {
        infoDir.mkdirs()
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (out.size() < MAX_INFO_BYTES) {
            val n = zip.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, minOf(n, MAX_INFO_BYTES - out.size()))
        }
        val safe = safeName(name).ifEmpty { "info.txt" }
        File(infoDir, "${prefix}_$safe").writeBytes(out.toByteArray())
    }

    /** Licence and credit texts that came with imported packs, as (file name, text). */
    fun packInfo(): List<Pair<String, String>> {
        @Suppress("UNUSED_VARIABLE") val touch = version
        return infoDir.listFiles()?.sortedBy { it.name }?.map { f ->
            f.name.split('_', limit = 3).last() to runCatching { f.readText(Charsets.UTF_8) }.getOrDefault("")
        } ?: emptyList()
    }

    fun shutdown() {
        player?.release()
        player = null
    }

    private fun safeName(text: String) = java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFC).filter { it != '/' && it != '\\' && it != ':' && it != '\u0000' }

    companion object {
        val EXTENSIONS = listOf("mp3", "ogg", "m4a", "wav", "opus")
        private const val MAX_FILES = 3000
        private const val MAX_INFO = 5
        private const val MAX_INFO_BYTES = 30_000
        private val INFO_NAMES = listOf("license", "licence", "readme", "credit", "notice", "copying", "attribution", "terms")
        private const val MAX_BYTES = 150L * 1024 * 1024
    }
}
