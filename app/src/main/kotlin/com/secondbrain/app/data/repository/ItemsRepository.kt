package com.secondbrain.app.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import com.secondbrain.app.data.local.ItemDao
import com.secondbrain.app.data.local.ItemEntity
import com.secondbrain.app.data.local.SettingsStore
import com.secondbrain.app.data.media.MediaStorage
import com.secondbrain.app.domain.model.AnalyticsSummary
import com.secondbrain.app.domain.model.BrainDataSource
import com.secondbrain.app.domain.model.Item
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.domain.model.NewItem
import com.secondbrain.app.domain.model.TagCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

data class AddItemResult(
  val item: Item,
  val duplicate: Boolean,
)

class ItemsRepository(
  private val dao: ItemDao,
  private val settingsStore: SettingsStore,
  private val mediaStorage: MediaStorage,
) : BrainDataSource {

  private val seedMutex = Mutex()

  suspend fun seedIfNeeded() {
    seedMutex.withLock {
      if (settingsStore.isSeeded()) return
      if (dao.countAll() > 0) {
        settingsStore.markSeeded()
        return
      }

      val now = Instant.now()
      val seeds = listOf(
        ItemEntity(
          id = UUID.randomUUID().toString(),
          type = ItemType.YOUTUBE.wireName,
          title = "How to build a second brain in 10 minutes",
          content = "https://www.youtube.com/watch?v=OP3dA2GcAh8",
          tag = "YouTube",
          source = ItemSource.MANUAL.wireName,
          sourceRef = "https://www.youtube.com/watch?v=OP3dA2GcAh8",
          createdAt = now.minus(3, ChronoUnit.HOURS).toString(),
          updatedAt = now.minus(3, ChronoUnit.HOURS).toString(),
        ),
        ItemEntity(
          id = UUID.randomUUID().toString(),
          type = ItemType.NOTE.wireName,
          title = "Ideas for the weekend",
          content = "Ideas for the weekend\n- Organize reading highlights\n- Try the new espresso roast\n- Long walk by the river",
          tag = "Ideas",
          source = ItemSource.MANUAL.wireName,
          sourceRef = null,
          createdAt = now.minus(28, ChronoUnit.HOURS).toString(),
          updatedAt = now.minus(28, ChronoUnit.HOURS).toString(),
        ),
        ItemEntity(
          id = UUID.randomUUID().toString(),
          type = ItemType.REEL.wireName,
          title = "Quick productivity tip",
          content = "https://www.instagram.com/reel/C8example01/",
          tag = "Reels",
          source = ItemSource.MANUAL.wireName,
          sourceRef = "https://www.instagram.com/reel/C8example01/",
          createdAt = now.minus(54, ChronoUnit.HOURS).toString(),
          updatedAt = now.minus(54, ChronoUnit.HOURS).toString(),
        ),
      )
      dao.insertAllIgnore(seeds)
      settingsStore.markSeeded()
    }
  }

  fun observeItems(
    type: ItemType? = null,
    tag: String? = null,
    search: String? = null,
    limit: Int = 50,
  ): Flow<List<Item>> {
    val query = buildFilterQuery(type, tag, search, limit)
    return dao.observeByRawQuery(query).map { rows -> rows.map { it.toDomain() } }
  }

  fun observeTypeCounts(): Flow<Pair<Int, Map<ItemType, Int>>> =
    dao.observeTypeCounts().map { rows ->
      val byType = ItemType.entries.associateWith { 0 }.toMutableMap()
      var total = 0
      for (row in rows) {
        val t = ItemType.fromWire(row.type)
        byType[t] = row.total
        total += row.total
      }
      total to byType
    }

  fun observeAnalyticsSummary(): Flow<AnalyticsSummary> {
    val sevenDaysAgoIso = Instant.now().minus(7, ChronoUnit.DAYS).toString()
    val ordered = listOf(ItemType.YOUTUBE, ItemType.REEL, ItemType.SCREENSHOT, ItemType.NOTE)

    return combine(
      observeTypeCounts(),
      dao.observeTopTags(10),
      dao.observeCountSince(sevenDaysAgoIso),
    ) { (total, byType), topTags, last7Days ->
      var topType: ItemType? = null
      var maxCount = 0
      for (t in ordered) {
        val c = byType[t] ?: 0
        if (c > maxCount) {
          maxCount = c
          topType = t
        }
      }
      AnalyticsSummary(
        total = total,
        last7Days = last7Days,
        topType = topType,
        byType = byType,
        topTags = topTags.map { TagCount(it.tag, it.count) },
      )
    }
  }

  suspend fun hasSourceRef(source: ItemSource, sourceRef: String): Boolean =
    dao.hasSourceRef(source.wireName, sourceRef)

  suspend fun addItem(newItem: NewItem): AddItemResult {
    val nowIso = Instant.now().toString()
    val createdAt = newItem.createdAt ?: nowIso
    val entity = ItemEntity(
      id = UUID.randomUUID().toString(),
      type = newItem.type.wireName,
      title = newItem.title,
      content = newItem.content,
      tag = newItem.tag,
      source = newItem.source.wireName,
      sourceRef = newItem.sourceRef,
      createdAt = createdAt,
      updatedAt = createdAt,
    )

    val rowId = dao.insertIgnore(entity)
    if (rowId == -1L && newItem.sourceRef != null) {
      val existing = dao.findBySourceRef(newItem.source.wireName, newItem.sourceRef)
      if (existing != null) {
        return AddItemResult(item = existing.toDomain(), duplicate = true)
      }
    }
    return AddItemResult(item = entity.toDomain(), duplicate = false)
  }

  suspend fun updateTitle(id: String, title: String) {
    dao.updateTitle(id, title, Instant.now().toString())
  }

  suspend fun deleteItem(id: String) {
    val existing = dao.getById(id)
    dao.deleteById(id)
    if (existing?.type == ItemType.SCREENSHOT.wireName) {
      mediaStorage.deleteLocalImage(existing.content)
    }
  }

  override suspend fun getRecent(days: Int, type: ItemType?, limit: Int): List<Item> {
    val sinceIso = Instant.now().minus(days.toLong(), ChronoUnit.DAYS).toString()
    return dao.getRecent(sinceIso, type?.wireName, limit).map { it.toDomain() }
  }

  override suspend fun getTopTagCluster(type: ItemType?, limit: Int): Pair<String?, List<Item>> {
    val topTag = dao.findTopTag(type?.wireName)
    if (topTag == null) {
      return null to dao.getFiltered(type?.wireName, null, limit).map { it.toDomain() }
    }
    return topTag to dao.getFiltered(type?.wireName, topTag, limit).map { it.toDomain() }
  }

  override suspend fun searchCandidates(terms: List<String>, type: ItemType?, limit: Int): List<Item> {
    if (terms.isEmpty()) {
      return dao.getFiltered(type?.wireName, null, limit).map { it.toDomain() }
    }

    val clauses = mutableListOf<String>()
    val args = mutableListOf<Any>()

    val termClauses = mutableListOf<String>()
    for (term in terms) {
      val pattern = "%${escapeLike(term)}%"
      termClauses += "(title LIKE ? ESCAPE '\\' OR tag LIKE ? ESCAPE '\\' OR (type IN ('note','youtube','reel') AND content LIKE ? ESCAPE '\\'))"
      args += pattern
      args += pattern
      args += pattern
    }
    clauses += "(${termClauses.joinToString(" OR ")})"

    if (type != null) {
      clauses += "type = ?"
      args += type.wireName
    }

    args += limit
    val sql = "SELECT * FROM items WHERE ${clauses.joinToString(" AND ")} ORDER BY created_at DESC LIMIT ?"
    return dao.searchByRawQuery(SimpleSQLiteQuery(sql, args.toTypedArray())).map { it.toDomain() }
  }

  private fun buildFilterQuery(
    type: ItemType?,
    tag: String?,
    search: String?,
    limit: Int,
  ): SimpleSQLiteQuery {
    val clauses = mutableListOf<String>()
    val args = mutableListOf<Any>()
    var joinFts = false

    val trimmed = search?.trim().orEmpty()
    val ftsTokens = trimmed
      .split(Regex("""\s+"""))
      .map { it.replace(Regex("""[^a-zA-Z0-9_]"""), "") }
      .filter { it.isNotEmpty() }

    if (trimmed.isNotEmpty()) {
      val pattern = "%${escapeLike(trimmed)}%"
      if (ftsTokens.isNotEmpty()) {
        joinFts = true
        val ftsQuery = ftsTokens.joinToString(" ") { "$it*" }
        clauses += "items_fts MATCH ?"
        args += ftsQuery
        // Never leak screenshot file paths into search hits
        clauses += "(items.type != 'screenshot' OR items.title LIKE ? ESCAPE '\\' OR items.tag LIKE ? ESCAPE '\\')"
        args += pattern
        args += pattern
      } else {
        clauses += "(items.title LIKE ? ESCAPE '\\' OR items.tag LIKE ? ESCAPE '\\' OR (items.type IN ('note','youtube','reel') AND items.content LIKE ? ESCAPE '\\'))"
        args += pattern
        args += pattern
        args += pattern
      }
    }

    if (type != null) {
      clauses += "items.type = ?"
      args += type.wireName
    }

    if (!tag.isNullOrEmpty()) {
      clauses += "items.tag = ?"
      args += tag
    }

    val fromClause = if (joinFts) {
      "FROM items JOIN items_fts ON items.rowid = items_fts.rowid"
    } else {
      "FROM items"
    }
    val whereClause = if (clauses.isEmpty()) "" else "WHERE ${clauses.joinToString(" AND ")}"
    args += limit

    val sql = "SELECT items.* $fromClause $whereClause ORDER BY items.created_at DESC LIMIT ?"
    return SimpleSQLiteQuery(sql, args.toTypedArray())
  }

  private fun escapeLike(value: String): String =
    value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
