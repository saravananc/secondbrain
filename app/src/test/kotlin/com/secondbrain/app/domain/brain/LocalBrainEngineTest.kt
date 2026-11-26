package com.secondbrain.app.domain.brain

import com.secondbrain.app.domain.model.BrainDataSource
import com.secondbrain.app.domain.model.BrainIntent
import com.secondbrain.app.domain.model.Item
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class LocalBrainEngineTest {
  private val fixedNow = Instant.parse("2026-11-25T12:00:00.000Z").toEpochMilli()

  private fun makeItem(
    id: String,
    type: ItemType,
    title: String,
    content: String = title,
    tag: String = "Note",
    createdAt: String = "2026-11-24T12:00:00.000Z",
  ) = Item(
    id = id,
    type = type,
    title = title,
    content = content,
    tag = tag,
    source = ItemSource.MANUAL,
    sourceRef = null,
    createdAt = createdAt,
    updatedAt = createdAt,
  )

  private fun fakeDataSource(items: List<Item>): BrainDataSource = object : BrainDataSource {
    override suspend fun getRecent(days: Int, type: ItemType?, limit: Int): List<Item> {
      val cutoff = fixedNow - days * 86_400_000L
      return items
        .filter { Instant.parse(it.createdAt).toEpochMilli() >= cutoff && (type == null || it.type == type) }
        .take(limit)
    }

    override suspend fun getTopTagCluster(type: ItemType?, limit: Int): Pair<String?, List<Item>> {
      val scoped = items.filter { type == null || it.type == type }
      val topTag = scoped
        .filter { it.tag.isNotEmpty() }
        .groupingBy { it.tag }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key
      val matched = if (topTag != null) scoped.filter { it.tag == topTag } else scoped
      return topTag to matched.take(limit)
    }

    override suspend fun searchCandidates(terms: List<String>, type: ItemType?, limit: Int): List<Item> {
      return items
        .filter { item ->
          if (type != null && item.type != type) return@filter false
          if (terms.isEmpty()) return@filter true
          val hay = "${item.title} ${item.tag} ${if (item.type == ItemType.SCREENSHOT) "" else item.content}".lowercase()
          terms.any { it in hay }
        }
        .take(limit)
    }
  }

  @Test
  fun `detectIntent handles quick prompt chips and natural queries`() {
    assertEquals(
      BrainIntent.Recent(type = ItemType.YOUTUBE, days = 7),
      LocalBrainEngine.detectIntent("Recent YouTube saves"),
    )
    assertEquals(
      BrainIntent.Top(type = ItemType.YOUTUBE),
      LocalBrainEngine.detectIntent("Top YouTube saves"),
    )
    assertEquals(
      BrainIntent.Recent(type = ItemType.NOTE, days = 7),
      LocalBrainEngine.detectIntent("Recent notes"),
    )
    assertEquals(
      BrainIntent.Recent(type = ItemType.NOTE, days = 3),
      LocalBrainEngine.detectIntent("notes from last 3 days"),
    )
    assertEquals(
      BrainIntent.Keyword(terms = listOf("budget"), type = null),
      LocalBrainEngine.detectIntent("What did I save about budget?"),
    )
  }

  @Test
  fun `ranks title match above content-only match`() = runTest {
    val contentMatch = makeItem(
      id = "1",
      type = ItemType.NOTE,
      title = "Monthly errands",
      content = "Need to update the household budget spreadsheet tonight",
      createdAt = "2026-11-25T10:00:00.000Z",
    )
    val titleMatch = makeItem(
      id = "2",
      type = ItemType.NOTE,
      title = "2026 Budget Plan",
      content = "Track monthly categories and savings targets",
      createdAt = "2026-11-20T10:00:00.000Z",
    )

    val engine = LocalBrainEngine(fakeDataSource(listOf(contentMatch, titleMatch))) { fixedNow }
    val result = engine.ask("Show my saved notes about budget")

    assertTrue(result.intent is BrainIntent.Keyword)
    assertEquals(listOf("2", "1"), result.items.map { it.id })
    assertTrue("2 notes" in result.summary)
  }

  @Test
  fun `returns recent youtube items for Recent YouTube saves`() = runTest {
    val items = listOf(
      makeItem(id = "yt1", type = ItemType.YOUTUBE, title = "Recent Video", createdAt = "2026-11-24T12:00:00.000Z"),
      makeItem(id = "yt2", type = ItemType.YOUTUBE, title = "Old Video", createdAt = "2026-10-01T12:00:00.000Z"),
      makeItem(id = "n1", type = ItemType.NOTE, title = "Recent Note", createdAt = "2026-11-24T12:00:00.000Z"),
    )

    val engine = LocalBrainEngine(fakeDataSource(items)) { fixedNow }
    val result = engine.ask("Recent YouTube saves")

    assertEquals(listOf("yt1"), result.items.map { it.id })
    assertTrue("1 recent YouTube video" in result.summary)
  }
}
