package com.example.nlu

/**
 * Normalizes Hindi (Devanagari), Hinglish, and English voice transcripts into
 * a canonical phonetic token space with subword character n-grams for semantic vector matching.
 */
object HinglishNormalizer {

    private val devanagariPhraseMap = linkedMapOf(
        "यूट्यूब" to "youtube",
        "व्हाट्सएप" to "whatsapp",
        "इंस्टाग्राम" to "instagram",
        "टेलीग्राम" to "telegram",
        "क्रोम" to "chrome",
        "सेटिंग्स" to "settings",
        "सेटिंग" to "settings",
        "वाईफाई" to "wifi",
        "वाई-फाई" to "wifi",
        "हॉटस्पॉट" to "hotspot",
        "ब्लूटूथ" to "bluetooth",
        "टरमक्स" to "termux",
        "टर्मक्स" to "termux",
        "कैमरा" to "camera",
        "कैलकुलेटर" to "calculator",
        "स्पॉटिफाई" to "spotify",
        "चाणक्य" to "chanakya",
        "खोलो" to "open",
        "खोल दो" to "open",
        "चलाओ" to "play start",
        "चला दो" to "play start",
        "बंद करो" to "stop close",
        "बंद कर दो" to "stop close",
        "रोको" to "stop pause",
        "वॉल्यूम" to "volume",
        "आवाज़" to "volume",
        "आवाज" to "volume",
        "बढ़ाओ" to "increase up",
        "तेज करो" to "increase up",
        "कम करो" to "decrease down",
        "धीमा करो" to "decrease down",
        "म्यूट" to "mute",
        "गाना" to "music song",
        "अगला" to "next",
        "पिछला" to "previous",
        "अलार्म" to "alarm",
        "टाइमर" to "timer",
        "रिमाइंडर" to "reminder",
        "याद रखो" to "remember save memory",
        "याद दिलाओ" to "remind memory recall",
        "भूल मत जाना" to "remember save memory",
        "कॉल" to "call",
        "फोन" to "call phone",
        "मैसेज" to "message",
        "संदेश" to "message",
        "खोजो" to "search",
        "ढूंढो" to "search find",
        "पढ़ाई" to "study jee",
        "फोकस" to "focus",
        "रील्स" to "reels",
        "शॉर्ट्स" to "shorts",
        "ब्लॉक" to "block",
        "स्क्रीन" to "screen",
        "पढ़ो" to "read",
        "नीचे" to "down",
        "ऊपर" to "up",
        "स्क्रॉल" to "scroll",
        "फाइल" to "file",
        "फाइल्स" to "files",
        "मिनट" to "minutes",
        "घंटा" to "hour",
        "बजे" to "clock",
        "सुबह" to "am morning",
        "शाम" to "pm evening",
        "रद्द" to "cancel",
        "कैंसल" to "cancel",
        "रिपोर्ट" to "report",
        "प्रोग्रेस" to "progress",
        "अनइंस्टॉल" to "uninstall",
        "हटाओ" to "remove uninstall",
        "शुरू" to "start",
        "करो" to "do",
        "करना" to "do",
        "चाहिए" to "want",
        "मुझे" to "i",
        "मेरा" to "my",
        "मेरी" to "my",
        "थोड़ा" to "little bit",
        "और" to "aur"
    )

    private val abbreviationMap = mapOf(
        "yt" to "youtube",
        "wa" to "whatsapp",
        "ig" to "instagram",
        "insta" to "instagram",
        "tg" to "telegram",
        "bt" to "bluetooth",
        "dnd" to "do not disturb",
        "vol" to "volume",
        "msg" to "message",
        "calc" to "calculator",
        "cam" to "camera",
        "phy" to "physics",
        "chem" to "chemistry",
        "maths" to "mathematics",
        "math" to "mathematics",
        "mins" to "minutes",
        "min" to "minutes",
        "hr" to "hour",
        "hrs" to "hours",
        "sec" to "seconds",
        "wifi" to "wifi",
        "wi-fi" to "wifi"
    )

    private val hinglishSynonyms = mapOf(
        "kholo" to "open",
        "kholna" to "open",
        "khol" to "open",
        "kholde" to "open",
        "chala" to "open play",
        "chalao" to "open play",
        "chalana" to "open play",
        "jaana" to "open go",
        "jana" to "open go",
        "laao" to "open",
        "dikhao" to "open show",
        "dikha" to "open show",
        "badhao" to "increase up",
        "badha" to "increase up",
        "zyada" to "increase up",
        "jyada" to "increase up",
        "tez" to "increase up",
        "ghatao" to "decrease down",
        "ghata" to "decrease down",
        "kam" to "decrease down",
        "dheema" to "decrease down",
        "awaz" to "volume",
        "awaaz" to "volume",
        "sound" to "volume",
        "gaana" to "music song",
        "gana" to "music song",
        "roko" to "stop pause",
        "rok" to "stop pause",
        "band" to "stop close",
        "padhai" to "study jee",
        "padhna" to "study jee",
        "parhai" to "study jee",
        "shuru" to "start",
        "lagao" to "set start",
        "laga" to "set start",
        "baje" to "alarm clock",
        "yaad" to "remember memory",
        "batao" to "tell recall check",
        "bata" to "tell recall check",
        "banao" to "create make",
        "bana" to "create make",
        "likho" to "write draft",
        "bhejo" to "send message",
        "milao" to "call dial",
        "dhundo" to "search find",
        "khojo" to "search find",
        "hatao" to "remove uninstall",
        "niche" to "down",
        "neeche" to "down",
        "upar" to "up",
        "oopar" to "up",
        "padho" to "read",
        "sunao" to "read speak",
        "ruko" to "cancel stop",
        "chhodo" to "cancel abort",
        "rehne" to "cancel abort",
        "mat" to "dont stop",
        "louder" to "volume increase up",
        "quieter" to "volume decrease down",
        "raise" to "increase up",
        "reduce" to "decrease down",
        "boost" to "increase up",
        "lower" to "decrease down",
        "padh" to "read",
        "picker" to "files document",
        "folder" to "files document",
        "downloads" to "files document",
        "explorer" to "files document"
    )

    private val hindiNumberWords = mapOf(
        "ek" to 1, "one" to 1,
        "do" to 2, "two" to 2,
        "teen" to 3, "three" to 3,
        "char" to 4, "chaar" to 4, "four" to 4,
        "paanch" to 5, "panch" to 5, "five" to 5,
        "chhe" to 6, "che" to 6, "six" to 6,
        "saat" to 7, "sat" to 7, "seven" to 7,
        "aath" to 8, "ath" to 8, "eight" to 8,
        "nau" to 9, "no" to 9, "nine" to 9,
        "das" to 10, "ten" to 10,
        "pandrah" to 15, "fifteen" to 15,
        "bees" to 20, "twenty" to 20,
        "pachis" to 25, "pachhis" to 25, "twentyfive" to 25,
        "tees" to 30, "thirty" to 30, "aadha" to 30,
        "chalis" to 40, "forty" to 40,
        "paitalis" to 45, "fortyfive" to 45,
        "pachas" to 50, "fifty" to 50,
        "saath" to 60, "sixty" to 60
    )

    private val fillerTokens = setOf(
        "chanakya", "hey", "ok", "okay", "yaar", "bhai", "boss", "sir",
        "zara", "jara", "please", "pls", "plz", "mere", "liye", "meri",
        "mera", "par", "pe", "mein", "me", "ko", "ki", "ka", "ke", "se",
        "toh", "to", "na", "hi", "bhi", "de", "do", "kar", "karo", "kr",
        "karde", "krde", "dena", "lena", "hai", "hain", "ho", "mujhe", "hum",
        "the", "a", "an", "can", "you", "could", "would", "just", "quickly"
    )

    fun normalize(raw: String): String {
        var text = raw.trim().lowercase()
        if (text.isEmpty()) return ""

        // Strip common wake-word prefix without discarding short commands
        text = text.replace(Regex("^(hey\\s+|ok\\s+|hello\\s+)?chanakya[,:\\s]*"), "")

        // Transliterate Devanagari phrases longest-first
        for ((dev, roman) in devanagariPhraseMap) {
            if (text.contains(dev)) {
                text = text.replace(dev, " $roman ")
            }
        }
        // Transliterate any remaining Devanagari characters phonetically
        if (text.any { it in '\u0900'..'\u097F' }) {
            text = transliterateDevanagariFallback(text)
        }

        text = text.replace(Regex("[^a-z0-9:\\.\\s/-]"), " ")
        val tokens = text.split(Regex("\\s+")).filter { it.isNotBlank() }

        val expanded = mutableListOf<String>()
        for (token in tokens) {
            val mappedAbbr = abbreviationMap[token] ?: token
            val mappedSyn = hinglishSynonyms[mappedAbbr] ?: mappedAbbr
            for (sub in mappedSyn.split(" ")) {
                if (sub.isNotBlank() && sub !in fillerTokens) {
                    expanded.add(sub)
                }
            }
        }

        // If aggressive filler stripping left empty (e.g. "cancel karo" -> "cancel"), fallback cleanly
        return if (expanded.isEmpty()) tokens.joinToString(" ") else expanded.joinToString(" ")
    }

    fun extractNumberMinutes(raw: String): Int? {
        val lower = raw.lowercase()
        Regex("(\\d{1,3})\\s*(hr|hrs|hour|hours|ghanta|ghante)").find(lower)?.let {
            val hrs = it.groupValues[1].toIntOrNull() ?: return@let
            return hrs * 60
        }
        Regex("(\\d{1,3})").find(lower)?.let {
            return it.groupValues[1].toIntOrNull()
        }
        val words = lower.split(Regex("\\s+"))
        for (w in words) {
            hindiNumberWords[w]?.let { return it }
        }
        return null
    }

    fun buildFeatureVector(normalizedText: String): Map<String, Double> {
        val vec = HashMap<String, Double>()
        val tokens = normalizedText.split(Regex("\\s+")).filter { it.isNotBlank() }
        for ((idx, tok) in tokens.withIndex()) {
            vec["w:$tok"] = (vec["w:$tok"] ?: 0.0) + 1.0
            if (idx + 1 < tokens.size) {
                val bigram = "${tok}_${tokens[idx + 1]}"
                vec["b:$bigram"] = (vec["b:$bigram"] ?: 0.0) + 0.85
            }
            if (tok.length >= 3) {
                for (i in 0..tok.length - 3) {
                    val tri = tok.substring(i, i + 3)
                    vec["c:$tri"] = (vec["c:$tri"] ?: 0.0) + 0.35
                }
            }
        }
        return vec
    }

    private fun transliterateDevanagariFallback(input: String): String {
        val sb = StringBuilder()
        for (ch in input) {
            val mapped = when (ch) {
                'अ', 'आ', 'ा' -> "a"
                'इ', 'ई', 'ि', 'ी' -> "i"
                'उ', 'ऊ', 'ु', 'ू' -> "u"
                'ए', 'ऐ', 'े', 'ै' -> "e"
                'ओ', 'औ', 'ो', 'ौ' -> "o"
                'क', 'ख' -> "k"
                'ग', 'घ' -> "g"
                'च', 'छ' -> "ch"
                'ज', 'झ' -> "j"
                'ट', 'ठ', 'त', 'थ' -> "t"
                'ड', 'ढ', 'द', 'ध' -> "d"
                'न', 'ण' -> "n"
                'प', 'फ' -> "p"
                'ब', 'भ' -> "b"
                'म' -> "m"
                'य' -> "y"
                'र' -> "r"
                'ल' -> "l"
                'व' -> "v"
                'श', 'ष', 'स' -> "s"
                'ह' -> "h"
                'ं', 'ँ' -> "n"
                '्' -> ""
                else -> ch.toString()
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}
