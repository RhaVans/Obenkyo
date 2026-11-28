package com.Obenkyo.domain

/**
 * Hepburn Romaji & Kana script converter preserving Obenkyo's kana-table input mappings
 * (e.g., SHI = SI, CHI = TI, TSU = TU, FU = HU, JI = ZI/DI, ZU = ZU/DU, N = WN).
 */
object KanaConverter {

    private val hiraganaToKatakanaOffset = 0x30A1 - 0x3041

    fun hiraganaToKatakana(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '\u3041'..'\u3096') {
                sb.append((ch.code + hiraganaToKatakanaOffset).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun katakanaToHiragana(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '\u30A1'..'\u30F6') {
                sb.append((ch.code - hiraganaToKatakanaOffset).toChar())
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun kanaToRomaji(input: String): String {
        val kata = hiraganaToKatakana(input)
        val out = StringBuilder()
        var i = 0
        while (i < kata.length) {
            val c = kata[i]
            if (c == 'ッ' && i + 1 < kata.length) {
                val nextDigraph = if (i + 2 < kata.length) digraphs[kata.substring(i + 1, i + 3)] else null
                val nextSingle = singles[kata[i + 1]]
                val nextRoma = nextDigraph ?: nextSingle
                if (!nextRoma.isNullOrEmpty()) {
                    val first = nextRoma[0]
                    out.append(if (first == 'c') 't' else first)
                }
                i++
                continue
            }
            if (c == 'ー' && out.isNotEmpty()) {
                val last = out[out.length - 1]
                when (last) {
                    'a' -> out.append('ā')
                    'i' -> out.append('ī')
                    'u' -> out.append('ū')
                    'e' -> out.append('ē')
                    'o' -> out.append('ō')
                }
                if (last in "aiueo") {
                    out.deleteCharAt(out.length - 2)
                }
                i++
                continue
            }
            if (i + 1 < kata.length) {
                val pair = kata.substring(i, i + 2)
                val mapped = digraphs[pair]
                if (mapped != null) {
                    out.append(mapped)
                    i += 2
                    continue
                }
            }
            if (c == 'ン' && i + 1 < kata.length) {
                val next = kata[i + 1]
                val nextRoma = singles[next]
                if (nextRoma != null && nextRoma[0] in "aiueoy") {
                    out.append("n'")
                    i++
                    continue
                }
            }
            out.append(singles[c] ?: c.toString())
            i++
        }
        return out.toString()
    }

    private val digraphs = mapOf(
        "キャ" to "kya", "キュ" to "kyu", "キョ" to "kyo",
        "シャ" to "sha", "シュ" to "shu", "ショ" to "sho",
        "チャ" to "cha", "チュ" to "chu", "チョ" to "cho",
        "ニャ" to "nya", "ニュ" to "nyu", "ニョ" to "nyo",
        "ヒャ" to "hya", "ヒュ" to "hyu", "ヒョ" to "hyo",
        "ミャ" to "mya", "ミュ" to "myu", "ミョ" to "myo",
        "リャ" to "rya", "リュ" to "ryu", "リョ" to "ryo",
        "ギャ" to "gya", "ギュ" to "gyu", "ギョ" to "gyo",
        "ジャ" to "ja", "ジュ" to "ju", "ジョ" to "jo",
        "ヂャ" to "ja", "ヂュ" to "ju", "ヂョ" to "jo",
        "ビャ" to "bya", "ビュ" to "byu", "ビョ" to "byo",
        "ピャ" to "pya", "ピュ" to "pyu", "ピョ" to "pyo",
        "ファ" to "fa", "フィ" to "fi", "フェ" to "fe", "フォ" to "fo",
        "ウィ" to "wi", "ウェ" to "we", "ウォ" to "wo",
        "ヴァ" to "va", "ヴィ" to "vi", "ヴェ" to "ve", "ヴォ" to "vo",
        "ティ" to "ti", "ディ" to "di", "デュ" to "dyu", "チェ" to "che",
        "シェ" to "she", "ジェ" to "je", "ツァ" to "tsa", "ツィ" to "tsi", "ツェ" to "tse", "ツォ" to "tso"
    )

    private val singles = mapOf(
        'ア' to "a", 'イ' to "i", 'ウ' to "u", 'エ' to "e", 'オ' to "o",
        'カ' to "ka", 'キ' to "ki", 'ク' to "ku", 'ケ' to "ke", 'コ' to "ko",
        'サ' to "sa", 'シ' to "shi", 'ス' to "su", 'セ' to "se", 'ソ' to "so",
        'タ' to "ta", 'チ' to "chi", 'ツ' to "tsu", 'テ' to "te", 'ト' to "to",
        'ナ' to "na", 'ニ' to "ni", 'ヌ' to "nu", 'ネ' to "ne", 'ノ' to "no",
        'ハ' to "ha", 'ヒ' to "hi", 'フ' to "fu", 'ヘ' to "he", 'ホ' to "ho",
        'マ' to "ma", 'ミ' to "mi", 'ム' to "mu", 'メ' to "me", 'モ' to "mo",
        'ヤ' to "ya", 'ユ' to "yu", 'ヨ' to "yo",
        'ラ' to "ra", 'リ' to "ri", 'ル' to "ru", 'レ' to "re", 'ロ' to "ro",
        'ワ' to "wa", 'ヲ' to "wo", 'ン' to "n",
        'ガ' to "ga", 'ギ' to "gi", 'グ' to "gu", 'ゲ' to "ge", 'ゴ' to "go",
        'ザ' to "za", 'ジ' to "ji", 'ズ' to "zu", 'ゼ' to "ze", 'ゾ' to "zo",
        'ダ' to "da", 'ヂ' to "ji", 'ヅ' to "zu", 'デ' to "de", 'ド' to "do",
        'バ' to "ba", 'ビ' to "bi", 'ブ' to "bu", 'ベ' to "be", 'ボ' to "bo",
        'パ' to "pa", 'ピ' to "pi", 'プ' to "pu", 'ペ' to "pe", 'ポ' to "po",
        'ヴ' to "vu", 'ァ' to "a", 'ィ' to "i", 'ゥ' to "u", 'ェ' to "e", 'ォ' to "o"
    )
}
