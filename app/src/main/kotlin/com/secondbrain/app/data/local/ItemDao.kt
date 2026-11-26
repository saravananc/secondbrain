package com.secondbrain.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

data class TypeCountRow(
  val type: String,
  val total: Int,
)

data class TagCountRow(
  val tag: String,
  val count: Int,
)

@Dao
interface ItemDao {
  @RawQuery(observedEntities = [ItemEntity::class, ItemFtsEntity::class])
  fun observeByRawQuery(query: SupportSQLiteQuery): Flow<List<ItemEntity>>

  @Query("SELECT type, COUNT(*) AS total FROM items GROUP BY type")
  fun observeTypeCounts(): Flow<List<TypeCountRow>>

  @Query(
    """
    SELECT tag, COUNT(*) AS count
    FROM items
    WHERE tag != ''
    GROUP BY tag
    ORDER BY count DESC, tag ASC
    LIMIT :limit
    """,
  )
  fun observeTopTags(limit: Int = 10): Flow<List<TagCountRow>>

  @Query("SELECT COUNT(*) FROM items WHERE created_at >= :sinceIso")
  fun observeCountSince(sinceIso: String): Flow<Int>

  @Query("SELECT COUNT(*) FROM items")
  suspend fun countAll(): Int

  @Query("SELECT * FROM items WHERE id = :id LIMIT 1")
  suspend fun getById(id: String): ItemEntity?

  @Query("SELECT * FROM items WHERE source = :source AND source_ref = :sourceRef LIMIT 1")
  suspend fun findBySourceRef(source: String, sourceRef: String): ItemEntity?

  @Query("SELECT EXISTS(SELECT 1 FROM items WHERE source = :source AND source_ref = :sourceRef)")
  suspend fun hasSourceRef(source: String, sourceRef: String): Boolean

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIgnore(entity: ItemEntity): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertAllIgnore(entities: List<ItemEntity>)

  @Query("UPDATE items SET title = :title, updated_at = :updatedAt WHERE id = :id")
  suspend fun updateTitle(id: String, title: String, updatedAt: String)

  @Query("DELETE FROM items WHERE id = :id")
  suspend fun deleteById(id: String)

  @Query(
    """
    SELECT * FROM items
    WHERE created_at >= :sinceIso
      AND (:type IS NULL OR type = :type)
    ORDER BY created_at DESC
    LIMIT :limit
    """,
  )
  suspend fun getRecent(sinceIso: String, type: String?, limit: Int): List<ItemEntity>

  @Query(
    """
    SELECT tag FROM items
    WHERE tag != ''
      AND (:type IS NULL OR type = :type)
    GROUP BY tag
    ORDER BY COUNT(*) DESC, MAX(created_at) DESC
    LIMIT 1
    """,
  )
  suspend fun findTopTag(type: String?): String?

  @Query(
    """
    SELECT * FROM items
    WHERE (:type IS NULL OR type = :type)
      AND (:tag IS NULL OR tag = :tag)
    ORDER BY created_at DESC
    LIMIT :limit
    """,
  )
  suspend fun getFiltered(type: String?, tag: String?, limit: Int): List<ItemEntity>

  @RawQuery
  suspend fun searchByRawQuery(query: SupportSQLiteQuery): List<ItemEntity>
}
