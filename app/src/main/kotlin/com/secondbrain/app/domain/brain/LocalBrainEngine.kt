package com.secondbrain.app.domain.brain

import com.secondbrain.app.domain.model.BrainAnswer
import com.secondbrain.app.domain.model.BrainDataSource
import com.secondbrain.app.domain.model.BrainEngine
import com.secondbrain.app.domain.model.BrainIntent
import com.secondbrain.app.domain.model.Item
import com.secondbrain.app.domain.model.ItemType
import java.time.Instant
import kotlin.math.exp
import kotlin.math.max

class LocalBrainEngine(
  private val dataSource: BrainDataSource,
  private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
) : BrainEngine {

  override suspend fun ask(question: String): BrainAnswer {
    val intent = detectIntent(question.trim())

    when (intent) {
      is BrainIntent.Recent -> {
        val items = dataSource.getRecent(intent.days, intent.type, MAX_RESULTS)
        if (items.isEmpty()) {
          val dayWord = if (intent.days == 1) "day" else "days"
          return BrainAnswer(
            intent = intent,
            items = emptyList(),
            summary = "No ${typeWord(intent.type, 2)} saved in the last ${intent.days} $dayWord. Try a prompt chip like 'Top YouTube saves'.",
          )
        }
        val label = typeWord(intent.type, items.size)
        val dayLabel = if (intent.days == 1) "24 hours" else "${intent.days} days"
        return BrainAnswer(
          intent = intent,
          items = items,
          summary = "Found ${items.size} recent $label from the last $dayLabel.",
        )
      }

      is BrainIntent.Top -> {
        val (tag, items) = dataSource.getTopTagCluster(intent.type, MAX_RESULTS)
        if (items.isEmpty()) {
          return BrainAnswer(
            intent = intent,
            items = emptyList(),
            summary = "No ${typeWord(intent.type, 2)} found yet. Try saving a few items or tapping 'Recent notes'.",
          )
        }
        val label = typeWord(intent.type, items.size)
        val tagPhrase = if (!tag.isNullOrEmpty()) " under #$tag" else ""
        return BrainAnswer(
          intent = intent,
          items = items,
          summary = "Showing your top ${items.size} $label$tagPhrase (largest tag group, newest first).",
        )
      }

      is BrainIntent.Keyword -> {
        if (intent.terms.isEmpty()) {
          if (intent.type != null) {
            val items = dataSource.getRecent(3650, intent.type, MAX_RESULTS)
            if (items.isNotEmpty()) {
              return BrainAnswer(
                intent = intent,
                items = items,
                summary = "Found ${items.size} saved ${typeWord(intent.type, items.size)}.",
              )
            }
          }
          return BrainAnswer(
            intent = intent,
            items = emptyList(),
            summary = "I couldn't find anything matching that. Try a quick prompt like 'Recent YouTube saves' or 'Top YouTube saves'.",
          )
        }

        val candidates = dataSource.searchCandidates(intent.terms, intent.type, CANDIDATE_LIMIT)
        val nowMs = nowMillisProvider()

        val ranked = candidates
          .map { item -> item to scoreItem(item, intent.terms, intent.type, nowMs) }
          .filter { (_, score) -> score > 0.0 }
          .sortedWith { (itemA, scoreA), (itemB, scoreB) ->
            val cmp = scoreB.compareTo(scoreA)
            if (cmp != 0) cmp else itemB.createdAt.compareTo(itemA.createdAt)
          }
          .take(MAX_RESULTS)
          .map { (item, _) -> item }

        if (ranked.isEmpty()) {
          return BrainAnswer(
            intent = intent,
            items = emptyList(),
            summary = "No matches for \"${intent.terms.joinToString(" ")}\". Try 'Recent YouTube saves' or 'Recent notes' instead.",
          )
        }

        val label = typeWord(intent.type, ranked.size)
        val termSummary = "'${intent.terms.joinToString(" ")}'"
        return BrainAnswer(
          intent = intent,
          items = ranked,
          summary = "Found ${ranked.size} $label mentioning $termSummary.",
        )
      }
    }
  }

  companion object {
    private const val MAX_RESULTS = 20
    private const val CANDIDATE_LIMIT = 200
    private const val DAY_MS = 86_400_000.0

    private val STOPWORDS = setOf(
      "a", "an", "the", "and", "or", "but", "in", "on", "at", "to", "for", "of",
      "with", "by", "from", "is", "are", "was", "were", "be", "been", "it", "this",
      "that", "these", "those", "do", "does", "did", "has", "have", "had", "can",
      "could", "would", "should", "will", "me", "you", "your", "all", "any", "some",
      "how", "when", "where", "who", "why", "my", "saved", "save", "show", "find",
      "about", "what", "i", "items", "item", "saves", "things",
    )

    private val TYPE_SYNONYMS: List<Pair<ItemType, List<String>>> = listOf(
      ItemType.YOUTUBE to listOf("youtube", "video", "videos", "yt", "watch"),
      ItemType.REEL to listOf("reel", "reels", "instagram", "insta", "ig"),
      ItemType.SCREENSHOT to listOf(
        "screenshot", "screenshots", "screen", "image", "images", "photo", "photos", "pic", "pics",
      ),
      ItemType.NOTE to listOf("note", "notes", "idea", "ideas", "text"),
    )

    private val ALL_TYPE_WORDS = TYPE_SYNONYMS.flatMap { it.second }.toSet()

    private val APOSTROPHES = Regex("""['’]""")
    private val NON_ALNUM = Regex("""[^a-z0-9\s]""")
    private val MULTI_SPACE = Regex("""\s+""")
    private val LAST_DAYS_REGEX = Regex("""\blast (\d+) days?\b""")
    private val RECENT_WORDS_REGEX = Regex("""\b(recent|latest|new|today|yesterday|this week)\b""")
    private val TODAY_REGEX = Regex("""\btoday\b""")
    private val YESTERDAY_REGEX = Regex("""\byesterday\b""")
    private val TOP_WORDS_REGEX = Regex("""\b(top|most|best|favorite|favorites|popular)\b""")

    fun normalizeQuestion(question: String): String =
      question
        .lowercase()
        .replace(APOSTROPHES, "")
        .replace(NON_ALNUM, " ")
        .replace(MULTI_SPACE, " ")
        .trim()

    fun detectType(normalized: String): ItemType? {
      val tokens = normalized.split(' ').filter { it.isNotEmpty() }
      for ((type, words) in TYPE_SYNONYMS) {
        if (words.any { it in tokens }) return type
      }
      return null
    }

    fun detectIntent(question: String): BrainIntent {
      val normalized = normalizeQuestion(question)
      val type = detectType(normalized)

      val lastDaysMatch = LAST_DAYS_REGEX.find(normalized)
      if (lastDaysMatch != null || RECENT_WORDS_REGEX.containsMatchIn(normalized)) {
        var days = 7
        if (lastDaysMatch != null) {
          val parsed = lastDaysMatch.groupValues[1].toIntOrNull()
          if (parsed != null && parsed > 0) days = parsed
        } else if (TODAY_REGEX.containsMatchIn(normalized)) {
          days = 1
        } else if (YESTERDAY_REGEX.containsMatchIn(normalized)) {
          days = 2
        }
        return BrainIntent.Recent(type = type, days = days)
      }

      if (TOP_WORDS_REGEX.containsMatchIn(normalized)) {
        return BrainIntent.Top(type = type)
      }

      val terms = normalized
        .split(' ')
        .filter { token ->
          token.isNotEmpty() &&
            token !in STOPWORDS &&
            !(type != null && token in ALL_TYPE_WORDS)
        }

      return BrainIntent.Keyword(terms = terms, type = type)
    }

    fun scoreItem(
      item: Item,
      terms: List<String>,
      detectedType: ItemType?,
      nowMs: Long,
    ): Double {
      val titleLower = item.title.lowercase()
      val tagLower = item.tag.lowercase()
      val contentLower = if (item.type == ItemType.SCREENSHOT) "" else item.content.lowercase()

      var lexicalScore = 0.0
      for (term in terms) {
        if (term in titleLower) {
          lexicalScore += 5.0
          val wordRegex = Regex("""\b${Regex.escape(term)}\b""", RegexOption.IGNORE_CASE)
          if (wordRegex.containsMatchIn(item.title)) {
            lexicalScore += 3.0
          }
        }

        if (tagLower == term) {
          lexicalScore += 6.0
        } else if (term in tagLower) {
          lexicalScore += 3.0
        }

        if (contentLower.isNotEmpty() && term in contentLower) {
          lexicalScore += 2.0
        }
      }

      if (terms.isNotEmpty() && lexicalScore == 0.0) return 0.0

      var total = lexicalScore
      if (detectedType != null && item.type == detectedType) {
        total += 4.0
      }

      val createdMs = runCatching { Instant.parse(item.createdAt).toEpochMilli() }.getOrNull()
      val ageDays = if (createdMs != null) max(0.0, (nowMs - createdMs) / DAY_MS) else 30.0
      total += 2.0 * exp(-ageDays / 14.0)

      return total
    }

    private fun typeWord(type: ItemType?, count: Int): String {
      if (type == null) return if (count == 1) "item" else "items"
      val (singular, plural) = when (type) {
        ItemType.YOUTUBE -> "YouTube video" to "YouTube videos"
        ItemType.REEL -> "Instagram Reel" to "Instagram Reels"
        ItemType.SCREENSHOT -> "screenshot" to "screenshots"
        ItemType.NOTE -> "note" to "notes"
      }
      return if (count == 1) singular else plural
    }
  }
}
