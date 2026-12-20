package com.sakura.japanese.data

/** One sentence of a reading text, or one line of a dialogue. [speaker] is empty in reading texts. */
data class StudyLine(val speaker: String, val jp: String, val kana: String, val romaji: String, val english: String)

data class StudyQuestion(val prompt: String, val answer: String, val wrong: List<String>, val why: String)

/** A reading text or a listening dialogue with its comprehension questions. */
data class StudyText(
    val id: String,
    val level: String,
    val title: String,
    val emoji: String,
    val setup: String,
    val lines: List<StudyLine>,
    val questions: List<StudyQuestion>,
) {
    /** The whole text as one string, for the synthetic voice. */
    val spoken: String get() = lines.joinToString(" ") { it.jp }
}

/** Reading passages and listening dialogues (added in version 2.5). Read from the APK, so they work offline. */
class StudyContent(private val open: (String) -> List<String>) {
    private fun parse(name: String): List<StudyText> {
        val result = mutableListOf<StudyText>()
        var head: List<String>? = null
        val lines = mutableListOf<StudyLine>()
        val questions = mutableListOf<StudyQuestion>()
        fun flush() {
            val h = head ?: return
            result.add(StudyText(h[1], h[2], h[3], h[4], h[5], lines.toList(), questions.toList()))
            lines.clear()
            questions.clear()
        }
        for (line in open(name)) {
            if (line.isBlank()) continue
            val r = line.split('\t')
            when (r[0]) {
                "P" -> { flush(); head = r }
                "S" -> lines.add(StudyLine(r[1], r[2], r[3], r[4], r[5]))
                "Q" -> questions.add(StudyQuestion(r[1], r[2], listOf(r[3], r[4], r[5]), r[6]))
            }
        }
        flush()
        return result
    }

    val readings: List<StudyText> by lazy { parse("reading.tsv") }
    val dialogues: List<StudyText> by lazy { parse("listening.tsv") }

    /** One reading text per destination of the Japan Journey (ids "t-<destination>", version 3.0). Not part of [readings]. */
    val travelReadings: List<StudyText> by lazy { parse("travel_reading.tsv") }

    fun travelReading(destination: String) = travelReadings.firstOrNull { it.id == "t-$destination" }

    fun reading(id: String) = readings.firstOrNull { it.id == id } ?: travelReadings.firstOrNull { it.id == id }
    fun dialogue(id: String) = dialogues.firstOrNull { it.id == id }

    /** Comprehension questions as quiz exercises. Option order is shuffled each time. */
    fun exercises(text: StudyText, kind: String): List<Exercise> = text.questions.mapIndexed { i, q ->
        Exercise.Choice(
            itemId = "p2$kind:${text.id}:$i",
            instruction = if (kind == "r") "Reading: ${text.title}" else "Listening: ${text.title}",
            prompt = q.prompt,
            options = (listOf(q.answer) + q.wrong).shuffled(),
            answer = q.answer,
            explanation = q.why,
            speak = if (kind == "l") text.spoken else "",
            audio = if (kind == "l") text.spoken else "",
        )
    }
}
