package com.secondbrain.app.domain.model

enum class ItemType(val wireName: String) {
  SCREENSHOT("screenshot"),
  REEL("reel"),
  YOUTUBE("youtube"),
  NOTE("note");

  companion object {
    fun fromWire(value: String): ItemType =
      entries.firstOrNull { it.wireName == value } ?: NOTE
  }
}

enum class ItemSource(val wireName: String) {
  MANUAL("manual"),
  SHARE_SHEET("share_sheet"),
  AUTO_SCREENSHOT("auto_screenshot");

  companion object {
    fun fromWire(value: String): ItemSource =
      entries.firstOrNull { it.wireName == value } ?: MANUAL
  }
}

data class Item(
  val id: String,
  val type: ItemType,
  val title: String,
  val content: String,
  val tag: String,
  val source: ItemSource,
  val sourceRef: String? = null,
  val createdAt: String,
  val updatedAt: String,
)

data class NewItem(
  val type: ItemType,
  val title: String,
  val content: String,
  val tag: String,
  val source: ItemSource,
  val sourceRef: String? = null,
  val createdAt: String? = null,
)

data class TagCount(
  val tag: String,
  val count: Int,
)

data class AnalyticsSummary(
  val total: Int = 0,
  val last7Days: Int = 0,
  val topType: ItemType? = null,
  val byType: Map<ItemType, Int> = emptyMap(),
  val topTags: List<TagCount> = emptyList(),
)

sealed interface BrainIntent {
  data class Recent(val type: ItemType? = null, val days: Int = 7) : BrainIntent
  data class Top(val type: ItemType? = null) : BrainIntent
  data class Keyword(val terms: List<String>, val type: ItemType? = null) : BrainIntent
}

data class BrainAnswer(
  val summary: String,
  val items: List<Item>,
  val intent: BrainIntent,
)

interface BrainEngine {
  suspend fun ask(question: String): BrainAnswer
}

interface BrainDataSource {
  suspend fun getRecent(days: Int, type: ItemType? = null, limit: Int = 20): List<Item>
  suspend fun getTopTagCluster(type: ItemType? = null, limit: Int = 20): Pair<String?, List<Item>>
  suspend fun searchCandidates(terms: List<String>, type: ItemType? = null, limit: Int = 200): List<Item>
}
