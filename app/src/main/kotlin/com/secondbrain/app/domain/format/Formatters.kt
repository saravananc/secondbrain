package com.secondbrain.app.domain.format

import com.secondbrain.app.domain.model.AnalyticsSummary
import com.secondbrain.app.domain.model.ItemType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
  val TYPE_LABELS: Map<ItemType, String> = mapOf(
    ItemType.YOUTUBE to "YouTube",
    ItemType.REEL to "Reels",
    ItemType.SCREENSHOT to "Screenshots",
    ItemType.NOTE to "Notes",
  )

  private val TYPE_NOUNS: Map<ItemType, Pair<String, String>> = mapOf(
    ItemType.YOUTUBE to ("video" to "videos"),
    ItemType.REEL to ("reel" to "reels"),
    ItemType.SCREENSHOT to ("screenshot" to "screenshots"),
    ItemType.NOTE to ("note" to "notes"),
  )

  private val ORDERED_TYPES = listOf(
    ItemType.YOUTUBE,
    ItemType.REEL,
    ItemType.SCREENSHOT,
    ItemType.NOTE,
  )

  private val DATE_SAME_YEAR = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
  private val DATE_DIFF_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

  fun formatRelativeTime(isoDate: String, nowMillis: Long = System.currentTimeMillis()): String {
    val instant = runCatching { Instant.parse(isoDate) }.getOrNull() ?: return ""
    val diffMs = nowMillis - instant.toEpochMilli()
    if (diffMs < 60_000L) return "Just now"

    val diffMins = diffMs / 60_000L
    if (diffMins < 60L) return "${diffMins}m ago"

    val diffHours = diffMs / 3_600_000L
    if (diffHours < 24L) return "${diffHours}h ago"

    val zone = ZoneId.systemDefault()
    val itemDate = instant.atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    if (itemDate == today.minusDays(1)) return "Yesterday"

    val fmt = if (itemDate.year == today.year) DATE_SAME_YEAR else DATE_DIFF_YEAR
    return itemDate.format(fmt)
  }

  fun buildSmartInsight(summary: AnalyticsSummary): String {
    if (summary.total == 0) return "Save something to see insights."

    var maxCount = 0
    val leaders = mutableListOf<ItemType>()
    for (type in ORDERED_TYPES) {
      val count = summary.byType[type] ?: 0
      if (count > maxCount) {
        maxCount = count
        leaders.clear()
        leaders.add(type)
      } else if (count == maxCount && count > 0) {
        leaders.add(type)
      }
    }

    if (leaders.isEmpty()) return "Save something to see insights."

    if (leaders.size == 1) {
      val winner = leaders[0]
      val (singular, plural) = TYPE_NOUNS.getValue(winner)
      val noun = if (maxCount == 1) singular else plural
      return "${TYPE_LABELS.getValue(winner)} is your top category with $maxCount saved $noun."
    }

    val first = TYPE_LABELS.getValue(leaders[0])
    val second = TYPE_LABELS.getValue(leaders[1])
    return "$first & $second lead your library with $maxCount saves each."
  }

  fun formatSummaryReport(
    summary: AnalyticsSummary,
    nowDate: LocalDate = LocalDate.now(),
  ): String {
    val formattedDate = nowDate.format(DATE_DIFF_YEAR)
    val typeLines = ORDERED_TYPES.map { type ->
      "• ${TYPE_LABELS.getValue(type)}: ${summary.byType[type] ?: 0}"
    }
    val topTagsLine = if (summary.topTags.isNotEmpty()) {
      summary.topTags.joinToString(", ") { "#${it.tag} (${it.count})" }
    } else {
      "None yet"
    }
    val topCategoryLabel = summary.topType?.let { TYPE_LABELS.getValue(it) } ?: "None"
    val insight = buildSmartInsight(summary)

    return buildList {
      add("🧠 Second Brain — Report ($formattedDate)")
      add("Total saved: ${summary.total} | Saved this week: ${summary.last7Days} | Top category: $topCategoryLabel")
      add("")
      add("By type")
      addAll(typeLines)
      add("")
      add("Top tags: $topTagsLine")
      add("Insight: $insight")
    }.joinToString("\n")
  }
}
