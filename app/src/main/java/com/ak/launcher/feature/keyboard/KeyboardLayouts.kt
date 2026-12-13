package com.ak.launcher.feature.keyboard

import com.ak.launcher.core.model.SecondLanguage

object KeyboardLayouts {

    // Exact Row 1: Q W E R T Y U I O P (1 2 3 4 5 6 7 8 9 0)
    val englishRow1: List<KeySpec> = listOf(
        KeySpec("q", "Q", "1"),
        KeySpec("w", "W", "2"),
        KeySpec("e", "E", "3"),
        KeySpec("r", "R", "4"),
        KeySpec("t", "T", "5"),
        KeySpec("y", "Y", "6"),
        KeySpec("u", "U", "7"),
        KeySpec("i", "I", "8"),
        KeySpec("o", "O", "9"),
        KeySpec("p", "P", "0"),
    )

    // Exact Row 2: A S D F G H J K L (@ * + - : / # ( ))
    val englishRow2: List<KeySpec> = listOf(
        KeySpec("a", "A", "@"),
        KeySpec("s", "S", "*"),
        KeySpec("d", "D", "+"),
        KeySpec("f", "F", "-"),
        KeySpec("g", "G", ":"),
        KeySpec("h", "H", "/"),
        KeySpec("j", "J", "#"),
        KeySpec("k", "K", "("),
        KeySpec("l", "L", ")"),
    )

    // Exact Row 3 middle letters: Z X C V B N M ($ | ' , . ! &)
    val englishRow3Letters: List<KeySpec> = listOf(
        KeySpec("z", "Z", "$"),
        KeySpec("x", "X", "|"),
        KeySpec("c", "C", "'"),
        KeySpec("v", "V", ","),
        KeySpec("b", "B", "."),
        KeySpec("n", "N", "!"),
        KeySpec("m", "M", "&"),
    )

    val symbolsRow1: List<KeySpec> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        .map { KeySpec("sym_$it", it) }

    val symbolsRow2: List<KeySpec> = listOf(
        KeySpec("sym_at", "@", "~"),
        KeySpec("sym_hash", "#", "`"),
        KeySpec("sym_dollar", "$", "€"),
        KeySpec("sym_under", "_", "%"),
        KeySpec("sym_amp", "&", "^"),
        KeySpec("sym_minus", "-", "="),
        KeySpec("sym_plus", "+", "\\"),
        KeySpec("sym_lparen", "(", "["),
        KeySpec("sym_rparen", ")", "]"),
    )

    val symbolsRow3Letters: List<KeySpec> = listOf(
        KeySpec("sym_star", "*", "{"),
        KeySpec("sym_quote", "\"", "}"),
        KeySpec("sym_apos", "'", "<"),
        KeySpec("sym_colon", ":", ">"),
        KeySpec("sym_semi", ";", "|"),
        KeySpec("sym_excl", "!", "/"),
        KeySpec("sym_comma", ",", "."),
    )

    val emojis: List<String> = listOf(
        "👍", "👌", "🔥", "⚡", "🚀", "🛰️", "💻", "🔒",
        "🔓", "⚠️", "✅", "❌", "📡", "🔋", "🌐", "🧭",
        "😀", "😎", "🤔", "🙏", "🎉", "💡", "🛠️", "📌",
    )

    fun rowsForLanguage(language: SecondLanguage, useSecondLanguage: Boolean): Triple<List<KeySpec>, List<KeySpec>, List<KeySpec>> {
        if (!useSecondLanguage || language == SecondLanguage.NONE) {
            return Triple(englishRow1, englishRow2, englishRow3Letters)
        }
        return when (language) {
            SecondLanguage.NONE -> Triple(englishRow1, englishRow2, englishRow3Letters)
            SecondLanguage.SPANISH -> Triple(
                englishRow1.map {
                    when (it.id) {
                        "e" -> it.copy(hint = "é")
                        "u" -> it.copy(hint = "ú")
                        "i" -> it.copy(hint = "í")
                        "o" -> it.copy(hint = "ó")
                        else -> it
                    }
                },
                englishRow2.map {
                    when (it.id) {
                        "a" -> it.copy(hint = "á")
                        "l" -> it.copy(hint = "ñ")
                        else -> it
                    }
                },
                englishRow3Letters.map {
                    when (it.id) {
                        "n" -> it.copy(hint = "¿")
                        "m" -> it.copy(hint = "¡")
                        else -> it
                    }
                },
            )
            SecondLanguage.FRENCH -> Triple(
                listOf("A", "Z", "E", "R", "T", "Y", "U", "I", "O", "P").mapIndexed { idx, ch ->
                    val hint = when (ch) {
                        "A" -> "à"
                        "E" -> "é"
                        "U" -> "ù"
                        else -> ((idx + 1) % 10).toString()
                    }
                    KeySpec("fr_$ch", ch, hint)
                },
                listOf("Q", "S", "D", "F", "G", "H", "J", "K", "L").mapIndexed { idx, ch ->
                    KeySpec("fr_$ch", ch, englishRow2[idx].hint)
                },
                listOf("W", "X", "C", "V", "B", "N", "M").mapIndexed { idx, ch ->
                    val hint = if (ch == "C") "ç" else englishRow3Letters[idx].hint
                    KeySpec("fr_$ch", ch, hint)
                },
            )
            SecondLanguage.GERMAN -> Triple(
                englishRow1.map {
                    when (it.id) {
                        "y" -> KeySpec("de_z", "Z", "6")
                        "u" -> it.copy(hint = "ü")
                        "o" -> it.copy(hint = "ö")
                        else -> it
                    }
                },
                englishRow2.map {
                    when (it.id) {
                        "a" -> it.copy(hint = "ä")
                        "s" -> it.copy(hint = "ß")
                        else -> it
                    }
                },
                englishRow3Letters.map {
                    if (it.id == "z") KeySpec("de_y", "Y", "$") else it
                },
            )
            SecondLanguage.RUSSIAN -> Triple(
                listOf("Й", "Ц", "У", "К", "Е", "Н", "Г", "Ш", "Щ", "З").mapIndexed { idx, ch ->
                    KeySpec("ru_1_$idx", ch, ((idx + 1) % 10).toString())
                },
                listOf("Ф", "Ы", "В", "А", "П", "Р", "О", "Л", "Д").mapIndexed { idx, ch ->
                    KeySpec("ru_2_$idx", ch, englishRow2[idx].hint)
                },
                listOf("Я", "Ч", "С", "М", "И", "Т", "Ь").mapIndexed { idx, ch ->
                    KeySpec("ru_3_$idx", ch, englishRow3Letters[idx].hint)
                },
            )
            SecondLanguage.ARABIC -> Triple(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح").mapIndexed { idx, ch ->
                    KeySpec("ar_1_$idx", ch, ((idx + 1) % 10).toString())
                },
                listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م").mapIndexed { idx, ch ->
                    KeySpec("ar_2_$idx", ch, englishRow2[idx].hint)
                },
                listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة").mapIndexed { idx, ch ->
                    KeySpec("ar_3_$idx", ch, englishRow3Letters[idx].hint)
                },
            )
        }
    }
}
