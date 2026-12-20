package com.sakura.japanese.data

/** Pure rules of the travel missions and travel memories (version 3.0). Free of Android classes, so they can be unit tested. */
object TravelRules {
    /** The six things that each give one collectible memory in a destination. */
    val TRIGGERS = listOf("visit", "vocab", "grammar", "talk", "mission", "reading")

    const val MISSION_XP = 20
    const val THREE_STAR_BONUS_XP = 10
    const val READING_PASS_PERCENT = 80

    fun missionId(destination: String) = "m_$destination"
    fun readingKey(destination: String) = "r:t-$destination"
    fun memoryId(destination: String, trigger: String) = "mem_${destination}_$trigger"

    /** 3 stars for no wrong reply, 2 for one, 1 for more. */
    fun stars(mistakes: Int): Int = when {
        mistakes <= 0 -> 3
        mistakes == 1 -> 2
        else -> 1
    }

    /** XP for a finished mission: paid when it is done for the first time, plus a bonus the first time it earns 3 stars. */
    fun missionXp(stars: Int, best: Int): Int {
        var xp = 0
        if (best <= 0) xp += MISSION_XP
        if (stars >= 3 && best < 3) xp += THREE_STAR_BONUS_XP
        return xp
    }

    fun missionStars(s: Phase2State, destination: String): Int = s.missions[missionId(destination)] ?: 0

    fun missionDone(s: Phase2State, destination: String) = missionStars(s, destination) > 0

    fun readingDone(s: Phase2State, destination: String) =
        (s.studyBest[readingKey(destination)] ?: 0) >= READING_PASS_PERCENT

    /** A memory is never stored: it is found when the thing that belongs to it has been done. */
    fun memoryFound(s: Phase2State, destination: String, trigger: String): Boolean = when (trigger) {
        "visit" -> destination in s.visited
        "vocab", "grammar", "talk" -> Phase2Rules.challengeId(destination, trigger) in s.challenges
        "mission" -> missionDone(s, destination)
        "reading" -> readingDone(s, destination)
        else -> false
    }

    fun memoriesFound(s: Phase2State, destination: String) = TRIGGERS.count { memoryFound(s, destination, it) }

    fun totalMemoriesFound(s: Phase2State, destinations: List<String>) = destinations.sumOf { memoriesFound(s, it) }

    fun missionsDone(s: Phase2State, destinations: List<String>) = destinations.count { missionDone(s, it) }

    fun threeStarMissions(s: Phase2State, destinations: List<String>) = destinations.count { missionStars(s, it) >= 3 }

    fun readingsDone(s: Phase2State, destinations: List<String>) = destinations.count { readingDone(s, it) }

    /** A destination is mastered when its three challenges, its mission and its reading are done and all six memories are found. */
    fun mastered(s: Phase2State, destination: String) =
        Phase2Rules.completed(s, destination) && memoriesFound(s, destination) == TRIGGERS.size

    fun masteredCount(s: Phase2State, destinations: List<String>) = destinations.count { mastered(s, it) }

    /** What Sakura suggests doing next in a destination, or null when everything there is done. */
    fun nextStep(s: Phase2State, destination: String): String? = when {
        destination !in s.visited -> "visit"
        Phase2Rules.challengeId(destination, "vocab") !in s.challenges -> "vocab"
        Phase2Rules.challengeId(destination, "grammar") !in s.challenges -> "grammar"
        Phase2Rules.challengeId(destination, "talk") !in s.challenges -> "talk"
        !missionDone(s, destination) -> "mission"
        !readingDone(s, destination) -> "reading"
        else -> null
    }

    /** The season of a month (1 to 12), for the seasonal backgrounds and falling petals, leaves or snow. */
    fun season(month: Int): String = when (month) {
        3, 4, 5 -> "spring"
        6, 7, 8 -> "summer"
        9, 10, 11 -> "autumn"
        else -> "winter"
    }

    /** How a still hidden memory can be found, for the album. */
    fun howToFind(trigger: String, destinationName: String): String = when (trigger) {
        "visit" -> "Visit $destinationName"
        "vocab" -> "Pass the vocabulary challenge in $destinationName"
        "grammar" -> "Pass the grammar challenge in $destinationName"
        "talk" -> "Pass the conversation challenge in $destinationName"
        "mission" -> "Finish the travel mission in $destinationName"
        "reading" -> "Score 80% or more on the $destinationName reading"
        else -> "Keep exploring $destinationName"
    }
}
