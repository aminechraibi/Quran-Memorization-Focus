package com.example.memorization

import com.example.data.local.AyahEntity
import com.example.data.local.AyahProgressEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Recall quality rating used by the SM-2 inspired spaced repetition scheduler.
 */
enum class ReviewQuality(val score: Int, val label: String) {
  AGAIN(1, "Again"),
  HARD(3, "Hard"),
  GOOD(4, "Good"),
  EASY(5, "Easy")
}

/**
 * Distinct behavioral modes for the memorization / unlock screen.
 */
enum class MemorizationMode(val label: String, val subtitle: String) {
  HIFZ("Hifz", "Memorize new verses with hiding, hints & SM-2"),
  TILAWA("Tilawa", "Read & listen without hiding or changing progress"),
  MURAJAA("Muraja'a", "Review due and bookmarked verses");

  companion object {
    fun fromString(value: String?): MemorizationMode =
      entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: HIFZ
  }
}

data class ScheduleUpdate(
  val easeFactor: Float,
  val intervalDays: Int,
  val reviewRepetitions: Int,
  val nextReviewTimestamp: Long,
  val difficultyLevel: Int,
  val isCompleted: Boolean
)

object SpacedRepetitionScheduler {
  const val MILLIS_PER_DAY = 86_400_000L

  fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return formatter.format(Date(nowMs))
  }

  /**
   * Computes the next SM-2 review schedule for a verse.
   */
  fun computeNext(
    current: AyahProgressEntity,
    quality: ReviewQuality,
    nowMs: Long = System.currentTimeMillis()
  ): ScheduleUpdate {
    val q = quality.score
    var ease = current.easeFactor.coerceIn(1.3f, 3.5f)
    var reps = current.reviewRepetitions.coerceAtLeast(0)
    var interval: Int

    if (q < 3) {
      reps = 0
      interval = 0
    } else {
      interval = when (reps) {
        0 -> 1
        1 -> 3
        else -> (current.intervalDays.coerceAtLeast(1) * ease).roundToInt().coerceAtLeast(2)
      }
      if (quality == ReviewQuality.EASY) {
        interval = (interval * 1.3f).roundToInt().coerceAtLeast(interval + 1)
      }
      reps += 1
    }

    val delta = 0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f)
    ease = (ease + delta).coerceIn(1.3f, 3.5f)
    if (q >= 3) {
      interval = interval.coerceIn(1, 365)
    }

    val difficulty = when (quality) {
      ReviewQuality.AGAIN -> 2
      ReviewQuality.HARD -> 1
      ReviewQuality.GOOD -> if (current.difficultyLevel > 0) current.difficultyLevel - 1 else 0
      ReviewQuality.EASY -> 0
    }

    // AGAIN keeps the passage immediately due in the review queue rather than marking it mastered.
    val nextTimestamp = if (q < 3) nowMs else nowMs + interval * MILLIS_PER_DAY
    val mastered = if (q < 3) false else true

    return ScheduleUpdate(
      easeFactor = ease,
      intervalDays = interval,
      reviewRepetitions = reps,
      nextReviewTimestamp = nextTimestamp,
      difficultyLevel = difficulty,
      isCompleted = mastered
    )
  }

  fun isDueForReview(progress: AyahProgressEntity, nowMs: Long = System.currentTimeMillis()): Boolean {
    if (!progress.isCompleted && progress.repetitionCount == 0 && !progress.isBookmarked) return false
    return progress.nextReviewTimestamp in 1L..nowMs ||
      (progress.isCompleted && progress.nextReviewTimestamp == 0L)
  }
}

/**
 * Pure domain helpers for quiet hours, snooze, and cooldown checks.
 */
object QuietHoursEvaluator {

  /**
   * Returns true if [minuteOfDay] (0..1439) falls within the [startMinutes, endMinutes) window.
   * Supports overnight ranges such as 22:00 (1320) -> 06:00 (360).
   */
  fun isInsideQuietWindow(
    enabled: Boolean,
    minuteOfDay: Int,
    startMinutes: Int,
    endMinutes: Int
  ): Boolean {
    if (!enabled) return false
    val m = ((minuteOfDay % 1440) + 1440) % 1440
    val start = ((startMinutes % 1440) + 1440) % 1440
    val end = ((endMinutes % 1440) + 1440) % 1440
    if (start == end) return false
    return if (start < end) {
      m in start until end
    } else {
      m >= start || m < end
    }
  }

  fun formatMinutesOfDay(minutes: Int): String {
    val safe = ((minutes % 1440) + 1440) % 1440
    val h = safe / 60
    val m = safe % 60
    return String.format(Locale.US, "%02d:%02d", h, m)
  }
}

/**
 * Finds real locally stored verses with overlapping normalized Arabic words (similar-verse
 * comparison / Mutashabihat helper). Never fabricates or mutates Quran text.
 */
object SimilarVerseFinder {

  private fun normalizeForComparison(text: String): Set<String> {
    val cleaned = text
      .replace(Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]"), "")
      .replace('ٱ', 'ا')
      .replace('إ', 'ا')
      .replace('أ', 'ا')
      .replace('آ', 'ا')
      .replace('ى', 'ي')
      .replace('ة', 'ه')
      .trim()
    return cleaned
      .split(Regex("\\s+"))
      .filter { it.length >= 2 }
      .toSet()
  }

  data class SimilarVerseMatch(
    val ayah: AyahEntity,
    val similarityScore: Float,
    val sharedWordsCount: Int
  )

  fun findSimilar(
    target: AyahEntity,
    candidates: List<AyahEntity>,
    maxResults: Int = 5,
    minScore: Float = 0.25f
  ): List<SimilarVerseMatch> {
    val targetTokens = normalizeForComparison(target.textArabic)
    if (targetTokens.size < 2) return emptyList()

    return candidates
      .asSequence()
      .filter { it.id != target.id && it.textArabic.isNotBlank() }
      .mapNotNull { candidate ->
        val candidateTokens = normalizeForComparison(candidate.textArabic)
        if (candidateTokens.size < 2) return@mapNotNull null
        val shared = targetTokens.intersect(candidateTokens).size
        if (shared < 2) return@mapNotNull null
        val union = (targetTokens.size + candidateTokens.size - shared).coerceAtLeast(1)
        val score = shared.toFloat() / union.toFloat()
        if (score >= minScore) {
          SimilarVerseMatch(candidate, score, shared)
        } else null
      }
      .sortedWith(compareByDescending<SimilarVerseMatch> { it.similarityScore }.thenByDescending { it.sharedWordsCount })
      .take(maxResults)
      .toList()
  }
}
