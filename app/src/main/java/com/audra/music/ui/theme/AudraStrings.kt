package com.audra.music.ui.theme

import com.audra.music.data.model.Track

/**
 * Unified lightweight live localization, offline lyrics romanization (Hangul, Hiragana/Katakana, Cyrillic),
 * and genre inference — mirrors desktop/src/utils/i18n.ts 1:1 so Mobile & Desktop stay consistent.
 */
object AudraStrings {

    private val dict: Map<String, Map<String, String>> = mapOf(
        "English" to mapOf(
            "home" to "Home",
            "explore" to "Explore",
            "library" to "Library",
            "settings" to "Settings",
            "searchSettings" to "Search settings, tonearm, lyrics, EQ…",
            "downloads" to "Downloads",
            "playback" to "Playback",
            "content" to "Content Preferences",
            "appearance" to "Appearance",
            "performance" to "Performance",
            "localMusic" to "Local Music",
            "storage" to "Storage",
            "yourData" to "Your data",
            "misc" to "Miscellaneous",
            "diagnostics" to "Diagnostics",
            "language" to "Language",
            "about" to "About Audra",
            "editProfile" to "Edit profile",
            "saveChanges" to "Save changes",
            "cancel" to "Cancel",
            "upNext" to "UP NEXT",
            "lyrics" to "LYRICS",
            "related" to "RELATED",
            "cachedSongs" to "Cached songs"
        ),
        "Filipino" to mapOf(
            "home" to "Tahanan",
            "explore" to "Tuklasin",
            "library" to "Library",
            "settings" to "Mga Setting",
            "searchSettings" to "Maghanap sa settings, tema, liriko, EQ…",
            "downloads" to "Mga Download",
            "playback" to "Pag-play",
            "content" to "Mga Nilalaman",
            "appearance" to "Hitsura",
            "performance" to "Bilis at Lakas",
            "localMusic" to "Lokal na Musika",
            "storage" to "Imbakan",
            "yourData" to "Iyong Datos",
            "misc" to "Iba Pa",
            "diagnostics" to "Diagnostics",
            "language" to "Wika",
            "about" to "Tungkol sa Audra",
            "editProfile" to "I-edit ang profile",
            "saveChanges" to "I-save",
            "cancel" to "Kanselahin",
            "upNext" to "SUSUNOD",
            "lyrics" to "LIRIKO",
            "related" to "KAUGNAY",
            "cachedSongs" to "Naka-cache na kanta"
        ),
        "Español" to mapOf(
            "home" to "Inicio",
            "explore" to "Explorar",
            "library" to "Biblioteca",
            "settings" to "Ajustes",
            "searchSettings" to "Buscar ajustes, tema, letras, EQ…",
            "downloads" to "Descargas",
            "playback" to "Reproducción",
            "content" to "Preferencias de contenido",
            "appearance" to "Apariencia",
            "performance" to "Rendimiento",
            "localMusic" to "Música local",
            "storage" to "Almacenamiento",
            "yourData" to "Tus datos",
            "misc" to "Varios",
            "diagnostics" to "Diagnóstico",
            "language" to "Idioma",
            "about" to "Acerca de Audra",
            "editProfile" to "Editar perfil",
            "saveChanges" to "Guardar cambios",
            "cancel" to "Cancelar",
            "upNext" to "A CONTINUACIÓN",
            "lyrics" to "LETRAS",
            "related" to "RELACIONADO",
            "cachedSongs" to "Canciones en caché"
        ),
        "日本語" to mapOf(
            "home" to "ホーム",
            "explore" to "探索",
            "library" to "ライブラリ",
            "settings" to "設定",
            "searchSettings" to "設定、テーマ、歌詞、EQを検索…",
            "downloads" to "ダウンロード",
            "playback" to "再生",
            "content" to "コンテンツ設定",
            "appearance" to "外観",
            "performance" to "パフォーマンス",
            "localMusic" to "ローカル音楽",
            "storage" to "ストレージ",
            "yourData" to "データ管理",
            "misc" to "その他",
            "diagnostics" to "診断",
            "language" to "言語",
            "about" to "Audra について",
            "editProfile" to "プロフィール編集",
            "saveChanges" to "変更を保存",
            "cancel" to "キャンセル",
            "upNext" to "次に再生",
            "lyrics" to "歌詞",
            "related" to "関連",
            "cachedSongs" to "キャッシュ済み"
        ),
        "한국어" to mapOf(
            "home" to "홈",
            "explore" to "둘러보기",
            "library" to "라이브러리",
            "settings" to "설정",
            "searchSettings" to "설정, 테마, 가사, EQ 검색…",
            "downloads" to "다운로드",
            "playback" to "재생",
            "content" to "콘텐츠 환경설정",
            "appearance" to "화면 및 테마",
            "performance" to "성능",
            "localMusic" to "로컬 음악",
            "storage" to "저장공간",
            "yourData" to "내 데이터",
            "misc" to "기타",
            "diagnostics" to "진단",
            "language" to "언어",
            "about" to "Audra 정보",
            "editProfile" to "프로필 편집",
            "saveChanges" to "변경사항 저장",
            "cancel" to "취소",
            "upNext" to "다음 재생",
            "lyrics" to "가사",
            "related" to "관련 항목",
            "cachedSongs" to "캐시된 곡"
        )
    )

    fun tr(language: String, key: String): String =
        dict[language]?.get(key) ?: dict["English"]?.get(key) ?: key

    private val hangulInitials = arrayOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp", "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h"
    )
    private val hangulVowels = arrayOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae", "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i"
    )
    private val hangulFinals = arrayOf(
        "", "k", "k", "k", "n", "n", "n", "t", "l", "k", "m", "p", "l", "l", "p", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t"
    )

    private val kanaMap = mapOf(
        "あ" to "a", "い" to "i", "う" to "u", "え" to "e", "お" to "o",
        "か" to "ka", "き" to "ki", "く" to "ku", "け" to "ke", "こ" to "ko",
        "さ" to "sa", "し" to "shi", "す" to "su", "せ" to "se", "そ" to "so",
        "た" to "ta", "ち" to "chi", "つ" to "tsu", "て" to "te", "と" to "to",
        "な" to "na", "に" to "ni", "ぬ" to "nu", "ね" to "ne", "の" to "no",
        "は" to "ha", "ひ" to "hi", "ふ" to "fu", "へ" to "he", "ほ" to "ho",
        "ま" to "ma", "み" to "mi", "む" to "mu", "め" to "me", "も" to "mo",
        "や" to "ya", "ゆ" to "yu", "よ" to "yo",
        "ら" to "ra", "り" to "ri", "る" to "ru", "れ" to "re", "ろ" to "ro",
        "わ" to "wa", "を" to "wo", "ん" to "n",
        "が" to "ga", "ぎ" to "gi", "ぐ" to "gu", "げ" to "ge", "ご" to "go",
        "ざ" to "za", "じ" to "ji", "ず" to "zu", "ぜ" to "ze", "ぞ" to "zo",
        "だ" to "da", "ぢ" to "ji", "づ" to "zu", "で" to "de", "ど" to "do",
        "ば" to "ba", "び" to "bi", "ぶ" to "bu", "べ" to "be", "ぼ" to "bo",
        "ぱ" to "pa", "ぴ" to "pi", "ぷ" to "pu", "ぺ" to "pe", "ぽ" to "po",
        "ぁ" to "a", "ぃ" to "i", "ぅ" to "u", "ぇ" to "e", "ぉ" to "o",
        "ゃ" to "ya", "ゅ" to "yu", "ょ" to "yo",
        "きゃ" to "kya", "きゅ" to "kyu", "きょ" to "kyo",
        "しゃ" to "sha", "しゅ" to "shu", "しょ" to "sho",
        "ちゃ" to "cha", "ちゅ" to "chu", "ちょ" to "cho",
        "にゃ" to "nya", "にゅ" to "nyu", "にょ" to "nyo",
        "ひゃ" to "hya", "ひゅ" to "hyu", "ひょ" to "hyo",
        "みゃ" to "mya", "みゅ" to "myu", "みょ" to "myo",
        "りゃ" to "rya", "りゅ" to "ryu", "りょ" to "ryo",
        "ぎゃ" to "gya", "ぎゅ" to "gyu", "ぎょ" to "gyo",
        "じゃ" to "ja", "じゅ" to "ju", "じょ" to "jo",
        "びゃ" to "bya", "びゅ" to "byu", "びょ" to "byo",
        "ぴゃ" to "pya", "ぴゅ" to "pyu", "ぴょ" to "pyo",
        "ー" to "-"
    )

    private val cyrillicMap = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo",
        'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m",
        'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'у' to "u",
        'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "shch",
        'ъ' to "", 'ы' to "y", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya"
    )

    private val nonLatinRegex = Regex("[\\uAC00-\\uD7A3\\u3040-\\u30FF\\u0400-\\u04FF]")

    fun romanizeLyricsLine(input: String): String {
        if (input.isBlank() || !nonLatinRegex.containsMatchIn(input)) return ""
        val sb = StringBuilder(input.length * 2)
        val norm = buildString(input.length) {
            for (c in input) {
                if (c.code in 0x30A1..0x30F6) append((c.code - 0x60).toChar()) else append(c)
            }
        }
        var i = 0
        while (i < norm.length) {
            val ch = norm[i]
            val code = ch.code
            if (code in 0xAC00..0xD7A3) {
                val idx = code - 0xAC00
                sb.append(hangulInitials[idx / 588])
                sb.append(hangulVowels[(idx % 588) / 28])
                sb.append(hangulFinals[idx % 28])
                i++
                continue
            }
            if (ch == 'っ' && i + 1 < norm.length) {
                val next2 = if (i + 2 < norm.length) norm.substring(i + 1, i + 3) else ""
                val nextRom = kanaMap[next2] ?: kanaMap[norm[i + 1].toString()]
                if (!nextRom.isNullOrEmpty()) sb.append(nextRom[0])
                i++
                continue
            }
            if (i + 1 < norm.length) {
                val pair = norm.substring(i, i + 2)
                val mapped = kanaMap[pair]
                if (mapped != null) {
                    sb.append(mapped)
                    i += 2
                    continue
                }
            }
            val singleKana = kanaMap[ch.toString()]
            if (singleKana != null) {
                sb.append(singleKana)
                i++
                continue
            }
            val lower = ch.lowercaseChar()
            val cyr = cyrillicMap[lower]
            if (cyr != null) {
                sb.append(if (ch != lower && cyr.isNotEmpty()) cyr.replaceFirstChar { it.uppercaseChar() } else cyr)
                i++
                continue
            }
            sb.append(ch)
            i++
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private val genreRules: List<Pair<String, Regex>> = listOf(
        "OPM / Filipino Pop" to Regex("ben&ben|cup of joe|iv of spades|december avenue|moira|arthur nery|zack tabudlo|sb19|bini|parokya|eraserheads|silent sanctuary|tj monterde|kyle raphael|rob deniel|earl agustin|maki|juan karlos|dionela|hev abi|flow g|al james|gloc-9|cueshe|sugarfree|up dharma", RegexOption.IGNORE_CASE),
        "K-Pop" to Regex("bts|blackpink|newjeans|twice|stray kids|seventeen|aespa|ive|le sserafim|exo|red velvet|jungkook|jimin|rose|lisa|iu|day6|bigbang|enhypen|txt|illit|babymonster|[\\uAC00-\\uD7A3]", RegexOption.IGNORE_CASE),
        "J-Pop / Anime" to Regex("yoasobi|ado|kenshi yonezu|official hige|radwimps|fujii kaze|mrs\\. green|king gnu|vaundy|aimer|one ok rock|zutomayo|[\\u3040-\\u30FF]", RegexOption.IGNORE_CASE),
        "R&B & Soul" to Regex("weeknd|sza|frank ocean|daniel caesar|giveon|brent faiyaz|summer walker|khalid|bruno mars|alicia keys|john legend|usher|chris brown|keshi|joji|lany|lauv", RegexOption.IGNORE_CASE),
        "Hip-Hop & Rap" to Regex("drake|kendrick|travis scott|kanye|eminem|j\\. cole|metro boomin|future|21 savage|playboi carti|tyler, the creator|post malone|lil |nicki minaj|doja cat|snoop|jay-z", RegexOption.IGNORE_CASE),
        "Rock & Alternative" to Regex("linkin park|coldplay|paramore|green day|my chemical romance|arctic monkeys|radiohead|nirvana|queen|oasis|maroon 5|imagine dragons|simple plan|fall out boy|one direction|the 1975|twenty one pilots", RegexOption.IGNORE_CASE),
        "Electronic & Dance" to Regex("calvin harris|david guetta|martin garrix|avicii|marshmello|skrillex|daft punk|fred again|illenium|zedd|kygo|chainsmokers|alan walker|tiesto|house|remix|edm", RegexOption.IGNORE_CASE),
        "Acoustic & Ballad" to Regex("ed sheeran|adele|sam smith|lewis capaldi|james arthur|calum scott|jamie miller|john mayer|taylor swift|olivia rodrigo|billie eilish|gracie abrams|laufey|acoustic|ballad", RegexOption.IGNORE_CASE)
    )

    fun inferGenres(tracks: List<Track>): List<Pair<String, Int>> {
        if (tracks.isEmpty()) return emptyList()
        val counts = LinkedHashMap<String, Int>()
        for (t in tracks) {
            val hay = "${t.artist} ${t.title} ${t.album}"
            val matched = genreRules.firstOrNull { it.second.containsMatchIn(hay) }?.first ?: "Pop & Contemporary"
            counts[matched] = (counts[matched] ?: 0) + 1
        }
        val total = tracks.size.coerceAtLeast(1)
        return counts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (g, c) -> g to ((c * 100) / total).coerceAtLeast(1) }
    }
}
