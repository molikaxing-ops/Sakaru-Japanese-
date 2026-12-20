package com.sakura.japanese.data

data class ConvoOption(
    val jp: String,
    val kana: String,
    val romaji: String,
    val english: String,
    val correct: Boolean,
    val feedback: String,
)

sealed class ConvoStep {
    data class Narration(val text: String) : ConvoStep()
    data class Npc(val jp: String, val kana: String, val romaji: String, val english: String) : ConvoStep()
    /** [hint] is what Sakura says when the learner asks for help. It is empty in the older conversations. */
    data class Reply(val options: List<ConvoOption>, val hint: String = "") : ConvoStep()
}

/** A scripted conversation. [level] is beginner, advanced or journey. */
data class Convo(
    val id: String,
    val group: String,
    val level: String,
    val title: String,
    val emoji: String,
    val setup: String,
    val steps: List<ConvoStep>,
) {
    val replyCount: Int get() = steps.count { it is ConvoStep.Reply }
}

data class JourneyWord(val jp: String, val kana: String, val romaji: String, val english: String)

data class JourneyQuestion(val prompt: String, val answer: String, val wrong: List<String>, val why: String)

data class Destination(
    val id: String,
    val name: String,
    val jp: String,
    val reading: String,
    val region: String,
    val scene: String,
    val lon: Float,
    val lat: Float,
    val emoji: String,
    val reward: String,
    val intro: String,
    val facts: List<String>,
    val words: List<JourneyWord>,
    val questions: List<JourneyQuestion>,
    val conversationId: String,
)

/** A travel mission (added in version 3.0): a scripted conversation with a goal, in one destination. */
data class Mission(
    val convo: Convo,
    val destination: String,
    val type: String,
    val goal: String,
    val objectives: List<String>,
) {
    val id: String get() = convo.id
}

/** A collectible travel memory. It is found by doing something in its destination (see TravelRules). */
data class TravelMemory(
    val id: String,
    val destination: String,
    val trigger: String,
    val emoji: String,
    val title: String,
    val kana: String,
    val romaji: String,
    val english: String,
) {
    /** The Japanese caption without the spaces between words. */
    val jp: String get() = kana.replace(" ", "")
}

data class Phrase(val jp: String, val kana: String, val romaji: String, val english: String)

data class PracticeQuestion(
    val category: String,
    val prompt: String,
    val answer: String,
    val wrong: List<String>,
    val why: String,
)

data class BuildSentence(val english: String, val jp: String, val kana: String, val romaji: String)

data class VerbForms(
    val kanji: String,
    val kana: String,
    val group: String,
    val english: String,
    val masu: String,
    val masen: String,
    val mashita: String,
    val masendeshita: String,
    val nai: String,
    val nakatta: String,
    val ta: String,
    val te: String,
)

data class AdjectiveForms(
    val type: String, // "i" or "na"
    val kanji: String,
    val kana: String,
    val english: String,
    val negative: String,
    val past: String,
    val pastNegative: String,
)

/** Content added in Phase 2. Read from the APK, so it works offline. */
class Phase2Content(private val open: (String) -> List<String>) {
    private fun rows(name: String): List<List<String>> =
        open(name).filter { it.isNotBlank() }.map { it.split('\t') }

    /** A conversation file parsed into conversations, plus the mission row of each (null when it has none). */
    private fun parseConvos(name: String): List<Pair<Convo, List<String>?>> {
        val result = mutableListOf<Pair<Convo, List<String>?>>()
        var head: List<String>? = null
        var mission: List<String>? = null
        var hint = ""
        val steps = mutableListOf<ConvoStep>()
        val options = mutableListOf<ConvoOption>()
        fun flushOptions() {
            if (options.isNotEmpty()) {
                steps.add(ConvoStep.Reply(options.toList(), hint))
                options.clear()
                hint = ""
            }
        }
        fun flush() {
            flushOptions()
            val h = head ?: return
            result.add(Convo(h[1], h[2], h[3], h[4], h[5], h[6], steps.toList()) to mission)
            steps.clear()
            mission = null
        }
        for (r in rows(name)) {
            when (r[0]) {
                "S" -> { flush(); head = r }
                "M" -> mission = r
                "T" -> { flushOptions(); steps.add(ConvoStep.Narration(r[1])) }
                "N" -> { flushOptions(); steps.add(ConvoStep.Npc(r[1], r[2], r[3], r[4])) }
                "H" -> { flushOptions(); hint = r[1] }
                "O" -> options.add(ConvoOption(r[1], r[2], r[3], r[4], r[5] == "1", r[6]))
            }
        }
        flush()
        return result
    }

    val conversations: List<Convo> by lazy { parseConvos("conversations.tsv").map { it.first } }

    /** The travel missions, one per destination (version 3.0). */
    val missions: List<Mission> by lazy {
        parseConvos("missions.tsv").mapNotNull { (convo, m) ->
            m?.let { Mission(convo, it[1], it[2], it[3], it[4].split('|')) }
        }
    }

    fun mission(id: String): Mission? = missions.firstOrNull { it.id == id }
    fun missionFor(destination: String): Mission? = missions.firstOrNull { it.destination == destination }

    /** The collectible travel memories, six per destination (version 3.0). */
    val memories: List<TravelMemory> by lazy {
        rows("memories.tsv").filter { it[0] == "M" }.map {
            TravelMemory(it[1], it[2], it[3], it[4], it[5], it[6], it[7], it[8])
        }
    }

    fun memoriesOf(destination: String): List<TravelMemory> = memories.filter { it.destination == destination }

    fun conversation(id: String): Convo? = conversations.firstOrNull { it.id == id }

    val destinations: List<Destination> by lazy {
        val result = mutableListOf<Destination>()
        var head: List<String>? = null
        var intro = ""
        var talk = ""
        val facts = mutableListOf<String>()
        val words = mutableListOf<JourneyWord>()
        val questions = mutableListOf<JourneyQuestion>()
        fun flush() {
            val h = head ?: return
            result.add(
                Destination(
                    h[1], h[2], h[3], h[4], h[5], h[6], h[7].toFloat(), h[8].toFloat(), h[9], h[10],
                    intro, facts.toList(), words.toList(), questions.toList(), talk,
                ),
            )
            facts.clear()
            words.clear()
            questions.clear()
        }
        for (r in rows("journey.tsv")) {
            when (r[0]) {
                "D" -> { flush(); head = r }
                "I" -> intro = r[1]
                "F" -> facts.add(r[1])
                "W" -> words.add(JourneyWord(r[1], r[2], r[3], r[4]))
                "Q" -> questions.add(JourneyQuestion(r[1], r[2], listOf(r[3], r[4], r[5]), r[6]))
                "V" -> talk = r[1]
            }
        }
        flush()
        result
    }

    fun destination(id: String): Destination? = destinations.firstOrNull { it.id == id }

    val phrases: List<Phrase> by lazy {
        (rows("daily.tsv") + rows("daily_plus.tsv")).filter { it[0] == "P" }.map { Phrase(it[1], it[2], it[3], it[4]) }
    }

    /** General cultural facts plus the facts of every destination. */
    val facts: List<String> by lazy {
        (rows("daily.tsv") + rows("daily_plus.tsv")).filter { it[0] == "C" }.map { it[1] } + destinations.flatMap { it.facts }
    }

    val practiceQuestions: List<PracticeQuestion> by lazy {
        rows("practice.tsv").filter { it[0] == "Q" }.map {
            PracticeQuestion(it[1], it[2], it[3], listOf(it[4], it[5], it[6]), it[7])
        }
    }

    val sentences: List<BuildSentence> by lazy {
        rows("practice.tsv").filter { it[0] == "B" }.map { BuildSentence(it[1], it[2], it[3], it[4]) }
    }

    val verbs: List<VerbForms> by lazy {
        rows("verbs.tsv").filter { it[0] == "V" }.map {
            VerbForms(it[1], it[2], it[3], it[4], it[5], it[6], it[7], it[8], it[9], it[10], it[11], it[12])
        }
    }

    val adjectives: List<AdjectiveForms> by lazy {
        rows("verbs.tsv").filter { it[0] == "A" }.map {
            AdjectiveForms(it[1], it[2], it[3], it[4], it[5], it[6], it[7])
        }
    }

    /** Outline polygons of Japan as interleaved lon, lat values. */
    val mapPolygons: List<FloatArray> by lazy {
        open("japan_map.txt").filter { it.isNotBlank() }.map { line ->
            val values = ArrayList<Float>()
            for (pair in line.trim().split(' ')) {
                val xy = pair.split(',')
                values.add(xy[0].toFloat())
                values.add(xy[1].toFloat())
            }
            values.toFloatArray()
        }
    }
}
