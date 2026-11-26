package com.secondbrain.app.domain.format

import com.secondbrain.app.domain.model.AnalyticsSummary
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.domain.model.TagCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class FormattersTest {
  @Test
  fun `formatRelativeTime formats minutes, hours, and just now`() {
    val now = Instant.parse("2026-11-26T12:00:00.000Z").toEpochMilli()
    assertEquals("Just now", Formatters.formatRelativeTime("2026-11-26T11:59:30.000Z", now))
    assertEquals("15m ago", Formatters.formatRelativeTime("2026-11-26T11:45:00.000Z", now))
    assertEquals("3h ago", Formatters.formatRelativeTime("2026-11-26T09:00:00.000Z", now))
  }

  @Test
  fun `buildSmartInsight handles empty, single leader, and ties`() {
    assertEquals("Save something to see insights.", Formatters.buildSmartInsight(AnalyticsSummary()))

    val single = AnalyticsSummary(
      total = 4,
      last7Days = 3,
      topType = ItemType.YOUTUBE,
      byType = mapOf(ItemType.YOUTUBE to 2, ItemType.NOTE to 1, ItemType.REEL to 1, ItemType.SCREENSHOT to 0),
    )
    assertEquals("YouTube is your top category with 2 saved videos.", Formatters.buildSmartInsight(single))

    val tie = AnalyticsSummary(
      total = 4,
      last7Days = 4,
      topType = ItemType.YOUTUBE,
      byType = mapOf(ItemType.YOUTUBE to 2, ItemType.NOTE to 2, ItemType.REEL to 0, ItemType.SCREENSHOT to 0),
    )
    assertEquals("YouTube & Notes lead your library with 2 saves each.", Formatters.buildSmartInsight(tie))
  }

  @Test
  fun `formatSummaryReport renders counts and top tags`() {
    val summary = AnalyticsSummary(
      total = 5,
      last7Days = 3,
      topType = ItemType.YOUTUBE,
      byType = mapOf(ItemType.YOUTUBE to 3, ItemType.REEL to 1, ItemType.SCREENSHOT to 0, ItemType.NOTE to 1),
      topTags = listOf(TagCount("YouTube", 3), TagCount("Ideas", 1)),
    )
    val report = Formatters.formatSummaryReport(summary, LocalDate.of(2026, 11, 26))
    assertTrue(report.contains("Total saved: 5 | Saved this week: 3 | Top category: YouTube"))
    assertTrue(report.contains("• YouTube: 3"))
    assertTrue(report.contains("Top tags: #YouTube (3), #Ideas (1)"))
  }
}
