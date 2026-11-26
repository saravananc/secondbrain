package com.secondbrain.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.secondbrain.app.domain.model.Item
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType

@Entity(
  tableName = "items",
  indices = [
    Index(value = ["type"]),
    Index(value = ["created_at"], orders = [Index.Order.DESC]),
    Index(value = ["tag"]),
    Index(value = ["source", "source_ref"], unique = true),
  ],
)
data class ItemEntity(
  @PrimaryKey val id: String,
  val type: String,
  val title: String,
  val content: String,
  val tag: String = "",
  val source: String = ItemSource.MANUAL.wireName,
  @ColumnInfo(name = "source_ref") val sourceRef: String? = null,
  @ColumnInfo(name = "created_at") val createdAt: String,
  @ColumnInfo(name = "updated_at") val updatedAt: String,
) {
  fun toDomain(): Item = Item(
    id = id,
    type = ItemType.fromWire(type),
    title = title,
    content = content,
    tag = tag,
    source = ItemSource.fromWire(source),
    sourceRef = sourceRef,
    createdAt = createdAt,
    updatedAt = updatedAt,
  )
}

@Fts4(contentEntity = ItemEntity::class)
@Entity(tableName = "items_fts")
data class ItemFtsEntity(
  val title: String,
  val content: String,
  val tag: String,
)
