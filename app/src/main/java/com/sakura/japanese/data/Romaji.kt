package com.sakura.japanese.data

/**
 * Turns romaji typed on any keyboard into kana, so the typing practice works without changing
 * the phone's keyboard. Kana typed with a Japanese keyboard passes through unchanged.
 */
object Romaji {
    private val table: Map<String, String> by lazy {
        val rows = "a あ|i い|u う|e え|o お|ka か|ki き|ku く|ke け|ko こ|ga が|gi ぎ|gu ぐ|ge げ|go ご|" +
            "sa さ|shi si し|su す|se せ|so そ|za ざ|ji zi じ|zu ず|ze ぜ|zo ぞ|ta た|chi ti ち|tsu tu つ|te て|to と|" +
            "da だ|di ぢ|du づ|de で|do ど|na な|ni に|nu ぬ|ne ね|no の|ha は|hi ひ|fu hu ふ|he へ|ho ほ|" +
            "ba ば|bi び|bu ぶ|be べ|bo ぼ|pa ぱ|pi ぴ|pu ぷ|pe ぺ|po ぽ|ma ま|mi み|mu む|me め|mo も|" +
            "ya や|yu ゆ|yo よ|ra ら|ri り|ru る|re れ|ro ろ|wa わ|wo を|xn ん|" +
            "kya きゃ|kyu きゅ|kyo きょ|gya ぎゃ|gyu ぎゅ|gyo ぎょ|sha sya しゃ|shu syu しゅ|sho syo しょ|" +
            "ja jya zya じゃ|ju jyu zyu じゅ|jo jyo zyo じょ|cha cya tya ちゃ|chu cyu tyu ちゅ|cho cyo tyo ちょ|" +
            "nya にゃ|nyu にゅ|nyo にょ|hya ひゃ|hyu ひゅ|hyo ひょ|bya びゃ|byu びゅ|byo びょ|" +
            "pya ぴゃ|pyu ぴゅ|pyo ぴょ|mya みゃ|myu みゅ|myo みょ|rya りゃ|ryu りゅ|ryo りょ|" +
            "fa ふぁ|fi ふぃ|fe ふぇ|fo ふぉ|je じぇ|che ちぇ|she しぇ|thi てぃ|dhi でぃ|wi うぃ|we うぇ|" +
            "va ゔぁ|vi ゔぃ|vu ゔ|ve ゔぇ|vo ゔぉ|xa la ぁ|xi li ぃ|xu lu ぅ|xe le ぇ|xo lo ぉ|" +
            "xya lya ゃ|xyu lyu ゅ|xyo lyo ょ|xtsu xtu ltu ltsu っ|tsa つぁ|dyu でゅ|- ー"
        val map = HashMap<String, String>()
        for (chunk in rows.split('|')) {
            val parts = chunk.split(' ')
            for (i in 0 until parts.size - 1) map[parts[i]] = parts.last()
        }
        map
    }

    private const val VOWELS = "aeiou"

    private fun isLetter(c: Char) = c in 'a'..'z'

    /**
     * Converts [input] to hiragana, or katakana when [katakana] is true. While the learner is still
     * typing ([final] false) a lone n at the end is kept as n, because it may become na, ni, …
     */
    fun toKana(input: String, katakana: Boolean = false, final: Boolean = true): String {
        val s = input.lowercase()
        val out = StringBuilder()
        // Pending "n" is kept as a plain 'n' character in out; kana never contains it.
        fun pendingN() = out.isNotEmpty() && out[out.length - 1] == 'n'
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (!isLetter(c) && c != '-' && c != '\'') {
                if (pendingN()) out.setCharAt(out.length - 1, 'ん')
                when (c) {
                    ' ' -> {}
                    ',' -> out.append('、')
                    '.' -> out.append('。')
                    '?' -> out.append('？')
                    '!' -> out.append('！')
                    else -> out.append(c)
                }
                i++
                continue
            }
            if (c == '\'') {
                if (pendingN()) out.setCharAt(out.length - 1, 'ん')
                i++
                continue
            }
            if (pendingN() && c != 'y' && c !in VOWELS) {
                out.setCharAt(out.length - 1, 'ん')
                if (c == 'n') {
                    val after = if (i + 1 < s.length) s[i + 1] else ' '
                    if (after !in VOWELS && after != 'y') {
                        i++ // "nn" before a consonant or the end is one ん
                        continue
                    }
                }
            }
            if (c == 't' && s.startsWith("ch", i + 1)) {
                out.append('っ') // matcha, tchi
                i++
                continue
            }
            if (i + 1 < s.length && s[i + 1] == c && isLetter(c) && c !in VOWELS && c != 'n') {
                out.append('っ')
                i++
                continue
            }
            var matched = false
            for (len in 4 downTo 1) {
                if (i + len > s.length) continue
                val kana = table[s.substring(i, i + len)] ?: continue
                out.append(kana)
                i += len
                matched = true
                break
            }
            if (matched) continue
            out.append(c) // an unfinished sound such as the k of "ka", or a lone n
            i++
        }
        if (final && pendingN()) out.setCharAt(out.length - 1, 'ん')
        val result = out.toString()
        return if (katakana) toKatakana(result) else result
    }

    fun toKatakana(s: String): String = s.map { if (it in 'ぁ'..'ゖ') it + 0x60 else it }.joinToString("")

    fun toHiragana(s: String): String = s.map { if (it in 'ァ'..'ヶ') it - 0x60 else it }.joinToString("")

    private val vowelRows = listOf(
        "あかさたなはまやらわがざだばぱぁゃ" to 'あ',
        "いきしちにひみりぎじぢびぴぃ" to 'い',
        "うくすつぬふむゆるぐずづぶぷぅゅゔ" to 'う',
        "えけせてねへめれげぜでべぺぇ" to 'え',
        "おこそとのほもよろをごぞどぼぽぉょ" to 'お',
    )

    /**
     * Normalises kana for comparison: katakana becomes hiragana, the long vowel mark is written out
     * as a vowel, spaces and punctuation go, and ティ / ディ become ち / じ (the same typed sounds).
     */
    fun loose(s: String): String {
        val h = toHiragana(s)
        val sb = StringBuilder()
        for (c in h) {
            if (c == 'ー' && sb.isNotEmpty()) {
                val prev = sb[sb.length - 1]
                sb.append(vowelRows.firstOrNull { prev in it.first }?.second ?: 'ー')
            } else if (c !in " 　。、？！.,?!") {
                sb.append(c)
            }
        }
        return sb.toString().replace("てぃ", "ち").replace("でぃ", "じ")
    }

    /** Like [loose], but a written は, を and へ may also be typed as they sound. */
    fun looseParticles(s: String): String = loose(s).replace('は', 'わ').replace('を', 'お').replace('へ', 'え')
}
