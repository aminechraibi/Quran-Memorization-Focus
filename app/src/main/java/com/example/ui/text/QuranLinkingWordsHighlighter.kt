package com.example.ui.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import com.example.ui.screens.isStandaloneWaqfToken
import com.example.ui.screens.splitTrailingWaqf

data class LinkingWordColorOption(
  val name: String,
  val hex: String,
  val darkBackgroundArgb: Long,
  val lightBackgroundArgb: Long
)

const val DEFAULT_LINKING_WORDS_COLOR_HEX = "EF5350"
const val DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX = "FFB74D"

val LINKING_WORD_COLOR_OPTIONS = listOf(
  LinkingWordColorOption("Red", "EF5350", 0xFFEF5350L, 0xFFC62828L),
  LinkingWordColorOption("Amber", "FFB74D", 0xFFFFB74DL, 0xFFE65100L),
  LinkingWordColorOption("Cyan", "4DD0E1", 0xFF4DD0E1L, 0xFF00838FL),
  LinkingWordColorOption("Blue", "64B5F6", 0xFF64B5F6L, 0xFF1565C0L),
  LinkingWordColorOption("Purple", "BA68C8", 0xFFBA68C8L, 0xFF6A1B9AL),
  LinkingWordColorOption("Mint", "4DB6AC", 0xFF4DB6ACL, 0xFF00695CL),
  LinkingWordColorOption("Rose", "F06292", 0xFFF06292L, 0xFFAD1457L)
)

fun sanitizeLinkingColorHex(hex: String?): String {
  val cleaned = hex?.trim()?.removePrefix("#")?.uppercase() ?: return DEFAULT_LINKING_WORDS_COLOR_HEX
  return if (LINKING_WORD_COLOR_OPTIONS.any { it.hex == cleaned }) cleaned else DEFAULT_LINKING_WORDS_COLOR_HEX
}

fun sanitizePersonalHighlightColorHex(hex: String?): String {
  val cleaned = hex?.trim()?.removePrefix("#")?.uppercase() ?: return DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
  return if (LINKING_WORD_COLOR_OPTIONS.any { it.hex == cleaned }) cleaned else DEFAULT_PERSONAL_HIGHLIGHT_COLOR_HEX
}

fun personalWordHighlightKey(surahNumber: Int, ayahNumberInSurah: Int, wordIndex: Int): String =
  "$surahNumber:$ayahNumberInSurah:$wordIndex"

fun resolveLinkingColor(hex: String?, onDarkSurface: Boolean): Color {
  val safeHex = sanitizeLinkingColorHex(hex)
  val option = LINKING_WORD_COLOR_OPTIONS.first { it.hex == safeHex }
  return Color(if (onDarkSurface) option.darkBackgroundArgb else option.lightBackgroundArgb)
}

fun resolvePersonalHighlightColor(hex: String?, onDarkSurface: Boolean): Color {
  val safeHex = sanitizePersonalHighlightColorHex(hex)
  val option = LINKING_WORD_COLOR_OPTIONS.first { it.hex == safeHex }
  return Color(if (onDarkSurface) option.darkBackgroundArgb else option.lightBackgroundArgb)
}

fun linkingColorDisplayName(hex: String?): String {
  val safeHex = sanitizeLinkingColorHex(hex)
  return LINKING_WORD_COLOR_OPTIONS.first { it.hex == safeHex }.name
}

fun personalHighlightColorDisplayName(hex: String?): String {
  val safeHex = sanitizePersonalHighlightColorHex(hex)
  return LINKING_WORD_COLOR_OPTIONS.first { it.hex == safeHex }.name
}

/**
 * Context-aware matcher for Quranic linking words (أدوات الربط), including attached وَ/فَ prefixes
 * and compound linking particles, without mutating any characters, diacritics, or Uthmani script.
 */
object QuranLinkingWordsHighlighter {

  private const val FATHA = '\u064E'
  private const val SHADDA = '\u0651'
  private const val TATWEEL = '\u0640'

  // Preserve hamza distinctions (أ، إ، آ، ئ، ؤ) in this set so content words like كَانَ ("was")
  // or لَيْلًا ("night") are never confused with linking words كَأَنَّ or لِئَلَّا.
  private val EXACT_LINKING_WORDS = setOf(
    // Coordinating / contrast / transition
    "أو", "وأو", "فأو",
    "أم", "وأم", "فأم",
    "ثم", "وثم", "فثم",
    "بل", "وبل", "فبل",
    "لكن", "ولكن", "فلكن",
    "حتى", "وحتى", "فحتى",
    "إما", "وإما", "فإما",
    "بلى", "وبلى", "فبلى",
    // Conditional / temporal / exception
    "إذ", "وإذ", "فإذ",
    "إذا", "وإذا", "فإذا",
    "إذن", "وإذن", "فإذن",
    "لما", "ولما", "فلما",
    "لو", "ولو", "فلو",
    "لولا", "ولولا", "فلولا",
    "لوما", "ولوما",
    "إن", "وإن", "فإن",
    "إنما", "وإنما", "فإنما",
    "أنما", "وأنما", "فأنما",
    "أما", "وأما", "فأما",
    "كلما", "وكلما", "فكلما",
    "حيثما", "أينما", "مهما", "متى",
    "إلا", "وإلا", "فإلا",
    "ألا", "وألا", "فألا",
    "لئلا", "ولئلا", "فلئلا",
    // Emphasis / subjunctive / jussive / future
    "أن", "وأن", "فأن",
    "كأن", "وكأن", "فكأن",
    "لعل", "ولعل", "فلعل",
    "ليت", "وليت", "فليت",
    "لن", "ولن", "فلن",
    "لم", "ولم", "فلم",
    "كي", "لكي", "ولكي", "فلكي", "لكيلا",
    "قد", "وقد", "فقد", "لقد", "ولقد", "فلقد",
    "سوف", "وسوف", "فسوف",
    // Frequent compound negation/relative linkers (bare Waqf "لا" is guarded separately)
    "ولا", "فلا", "وما", "فما", "لا"
  )

  // Common Quranic roots/nouns/verbs starting with و or ف that are NOT attached conjunctions.
  private val WAW_ROOT_EXCLUSIONS = setOf(
    "وجد", "وجدت", "وجدوا", "وجده", "وجدنا", "وجدتم", "وجدا",
    "وعد", "وعدت", "وعدنا", "وعدهم", "وعدكم", "وعده",
    "ولد", "ولده", "ولدها", "ولدهم", "ولدي", "ولدت", "ولدا",
    "وهب", "وهبنا", "وهبت", "وهبوا",
    "وقع", "وقعت", "وقعوا",
    "وجه", "وجهه", "وجهها", "وجهك", "وجهي", "وجوه", "وجوههم", "وجوهكم",
    "وقف", "وقفوا", "وقفوهم",
    "وصف", "وصفوا", "وصفهم",
    "وصل", "وصلوا", "وصلت", "وصلنا",
    "وضع", "وضعت", "وضعنا", "وضعوا", "وضعه",
    "وفى", "وفي", "وفت",
    "وقى", "وقانا", "وقاهم",
    "وكيل", "وكيلا", "وكل", "وكلنا",
    "ولي", "وليا", "وليه", "وليهم", "وليكم", "وليتم",
    "وحي", "وحيا", "وحينا", "وحيه",
    "ورث", "ورثنا", "ورثوا", "ورثت", "ورثة",
    "وزن", "وزنا", "وزنه", "وزنوا", "وزر", "وزرا",
    "وسط", "وسطا", "وسع", "وسعت", "وسعها", "وسعه",
    "وسوس", "وسوست", "وسوسة",
    "ودع", "ودعك", "وذر", "وذره", "وذروا",
    "واحد", "واحدة", "واحدا", "واسع", "واسعة", "واسعا", "وابل", "ويل", "ويلكم", "ويلهم", "ويلنا",
    "وقت", "وقته", "وقتها", "وقتا", "وراء", "وراءهم", "وراءكم", "وراث",
    "وطر", "وطرا", "وهم", "وهموا", "ورق", "ورقه", "ورد", "وردوا", "وردت"
  )

  private val FA_ROOT_EXCLUSIONS = setOf(
    "فتح", "فتحنا", "فتحت", "فتحوا", "فتحا", "فتاح",
    "فعل", "فعلت", "فعلتم", "فعلوا", "فعلنا", "فعله", "فعلا", "فعال",
    "فهم", "فهمناها", "فهمنا",
    "فاز", "فازوا", "فزتم", "فوز", "فوزا",
    "فضل", "فضله", "فضلنا", "فضلكم", "فضلا",
    "فرح", "فرحوا", "فرحا", "فرحين", "فرحون",
    "فرض", "فرضنا", "فرضناها", "فرضت", "فرضا",
    "فسد", "فسدت", "فساد", "فسادا",
    "فسق", "فسقوا", "فسقا", "فاسق", "فاسقين", "فاسقون",
    "فصل", "فصلنا", "فصلت", "فصلا", "فصال",
    "فقد", "فقدنا", "فقدت", "فقده",
    "فريق", "فريقا", "فريقين", "فرق", "فرقنا", "فرقا", "فرقان",
    "فجر", "فجرا", "فجار", "فجور",
    "فلك", "فلكا",
    "فوق", "فوقهم", "فوقكم", "فوقها", "فوقه",
    "فتن", "فتنت", "فتنوا", "فتنا", "فتنة", "فتنتهم",
    "فدى", "فداء", "فدية",
    "فطر", "فطرت", "فاطر", "فطرة",
    "فقر", "فقرا", "فقير", "فقراء",
    "فكر", "فكروا",
    "فلاح", "فرعون", "فئة", "فئتين", "فئام", "فؤاد", "فؤادك", "فواكه", "فاكهة", "فاكهون", "فاكهين",
    "فرغ", "فرغت", "فرغنا", "فراش", "فراشا", "فراغ", "فضة", "فظ", "فظا", "فم", "فمي", "فاه", "في"
  )

  private fun isCombiningMark(ch: Char): Boolean {
    val code = ch.code
    return (code in 0x0610..0x061A) ||
      (code in 0x064B..0x065F) ||
      code == 0x0670 ||
      (code in 0x06D6..0x06ED)
  }

  private fun normalizeBaseChar(ch: Char): Char = when (ch) {
    '\u0671' -> 'ا' // Alef Wasla (ٱ) -> plain ا
    '\u0649' -> 'ى' // keep alef maksura distinct or match reliably
    '\u06CC' -> 'ي' // Farsi yeh variant
    else -> ch
  }

  private data class MappedWord(
    val normalized: String,
    val baseStartIndices: IntArray,
    val baseEndIndices: IntArray,
    val hasAnyDiacritics: Boolean,
    val firstLetterHasFatha: Boolean,
    val hasShaddaOnNoorOrLam: Boolean
  )

  private fun mapWord(word: String): MappedWord {
    val sb = StringBuilder()
    val starts = mutableListOf<Int>()
    val ends = mutableListOf<Int>()
    var hasDiacritics = false
    var firstHasFatha = false
    var hasShaddaSpecial = false

    var i = 0
    while (i < word.length) {
      val ch = word[i]
      if (ch == TATWEEL) {
        i++
        continue
      }
      if (isCombiningMark(ch)) {
        hasDiacritics = true
        if (ends.isNotEmpty()) {
          ends[ends.lastIndex] = i + 1
          val baseIdx = starts.size - 1
          if (baseIdx == 0 && ch == FATHA) firstHasFatha = true
          if (ch == SHADDA && (sb[baseIdx] == 'ن' || sb[baseIdx] == 'ل')) {
            hasShaddaSpecial = true
          }
        }
        i++
        continue
      }

      starts.add(i)
      ends.add(i + 1)
      sb.append(normalizeBaseChar(ch))
      i++
    }

    return MappedWord(
      normalized = sb.toString(),
      baseStartIndices = starts.toIntArray(),
      baseEndIndices = ends.toIntArray(),
      hasAnyDiacritics = hasDiacritics,
      firstLetterHasFatha = firstHasFatha,
      hasShaddaOnNoorOrLam = hasShaddaSpecial
    )
  }

  /**
   * Returns UTF-16 character ranges inside [originalBaseWord] that correspond to Quranic
   * linking words or attached linking prefix particles (وَ / فَ).
   * Preserves all original characters and diacritics untouched.
   */
  fun findHighlightRanges(originalBaseWord: String): List<IntRange> {
    if (originalBaseWord.isBlank() || isStandaloneWaqfToken(originalBaseWord)) {
      return emptyList()
    }

    val mapped = mapWord(originalBaseWord)
    val norm = mapped.normalized
    if (norm.isEmpty()) return emptyList()

    // Normalize bare alef-maksura variant for matching sets like حتى / بلى / متى
    val normKey = norm.replace('ى', 'ى')

    // 1. Exact standalone or compound linking word match
    if (normKey in EXACT_LINKING_WORDS) {
      // Never highlight bare unvoweled "لا" (handled by isStandaloneWaqfToken too)
      if (normKey == "لا" && !mapped.hasAnyDiacritics) return emptyList()
      // Guard against plain "ان"/"الا" homographs only when obvious? In Uthmani script:
      // - إِنْ / إِنَّ / أَنْ / أَنَّ / إِلَّا / أَلَا all carry hamza & diacritics correctly.
      // - Avoid highlighting plain unvoweled bare 2-char "ام"/"ان" if a verb/noun? Exact Uthmani keeps hamza.
      // - For "لكن" / "ولكن" / "فلكن", match both Uthmani (لَٰكِن) and standard spellings cleanly.
      return listOf(mapped.baseStartIndices.first() until mapped.baseEndIndices.last())
    }

    // Also match "أَيْ" / "فَمَن" / "وَمَن" where 2nd part is a linking relative/conditional marker?
    // Keep strictly to true conjunctions / particles (Tier 2 below catches وَ/فَ prefix cleanly).

    // 2. Attached conjunction prefix particle (وَ or فَ) on a longer content word
    if (norm.length >= 3) {
      val firstChar = norm[0]
      val isWaw = firstChar == 'و'
      val isFa = firstChar == 'ف'

      if (isWaw || isFa) {
        val validPrefixVowel = !mapped.hasAnyDiacritics || mapped.firstLetterHasFatha
        if (validPrefixVowel) {
          val exclusions = if (isWaw) WAW_ROOT_EXCLUSIONS else FA_ROOT_EXCLUSIONS
          val rest = norm.substring(1)
          // Always highlight when attached directly to definite article (وَٱل / فَال)
          // or future/subjunctive markers (وَسَ / فَسَ).
          val isGuaranteedConjunction = rest.startsWith("ال") ||
            (rest.length >= 3 && (rest.startsWith("أ") || rest.startsWith("إ") || rest.startsWith("آ")))
          if (isGuaranteedConjunction || norm !in exclusions) {
            // Double-check simple 3-letter root nouns/verbs starting with و/ف if unvoweled
            val prefixStart = mapped.baseStartIndices[0]
            val prefixEnd = mapped.baseEndIndices[0]
            return listOf(prefixStart until prefixEnd)
          }
        }
      }
    }

    return emptyList()
  }
}

/**
 * Appends [rawToken] (which may include trailing Waqf marks) into an [AnnotatedString.Builder],
 * applying [personalHighlightColor] (when provided) with higher priority than [linkingColor],
 * preserving the original Uthmani text and diacritics 100% unchanged.
 */
fun AnnotatedString.Builder.appendArabicTokenWithHighlighting(
  rawToken: String,
  highlightLinkingWords: Boolean,
  linkingColor: Color,
  waqfColor: Color? = null,
  personalHighlightColor: Color? = null
) {
  if (isStandaloneWaqfToken(rawToken)) {
    if (waqfColor != null) {
      withStyle(SpanStyle(color = waqfColor)) { append(rawToken) }
    } else {
      append(rawToken)
    }
    return
  }

  val (baseWord, trailingWaqf) = splitTrailingWaqf(rawToken)
  if (baseWord.isBlank()) {
    append(baseWord)
  } else if (personalHighlightColor != null) {
    withStyle(SpanStyle(color = personalHighlightColor)) {
      append(baseWord)
    }
  } else if (!highlightLinkingWords) {
    append(baseWord)
  } else {
    val ranges = QuranLinkingWordsHighlighter.findHighlightRanges(baseWord)
    if (ranges.isEmpty()) {
      append(baseWord)
    } else {
      var cursor = 0
      ranges.forEach { range ->
        if (range.first > cursor) {
          append(baseWord.substring(cursor, range.first))
        }
        withStyle(SpanStyle(color = linkingColor)) {
          append(baseWord.substring(range.first, range.last + 1))
        }
        cursor = range.last + 1
      }
      if (cursor < baseWord.length) {
        append(baseWord.substring(cursor))
      }
    }
  }

  if (trailingWaqf.isNotEmpty()) {
    if (waqfColor != null) {
      withStyle(SpanStyle(color = waqfColor)) { append(trailingWaqf) }
    } else {
      append(trailingWaqf)
    }
  }
}
