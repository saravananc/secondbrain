package com.secondbrain.app.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.secondbrain.app.domain.classify.ShareUriGuard
import com.secondbrain.app.domain.classify.UrlNormalizer
import com.secondbrain.app.domain.format.Formatters
import com.secondbrain.app.domain.model.Item
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.ui.theme.BrandColors
import com.secondbrain.app.ui.theme.Radii
import com.secondbrain.app.ui.theme.Spacing

@Composable
fun TypeBadge(type: ItemType, labelPrefix: String? = null) {
  val tint = BrandColors.typeColor(type)
  val (label, icon) = when (type) {
    ItemType.YOUTUBE -> "YouTube" to Icons.Outlined.PlayCircleOutline
    ItemType.REEL -> "Reel" to Icons.Outlined.Movie
    ItemType.SCREENSHOT -> "Screenshot" to Icons.Outlined.Image
    ItemType.NOTE -> "Note" to Icons.Outlined.Description
  }
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
    modifier = Modifier
      .clip(RoundedCornerShape(Radii.Chip))
      .background(BrandColors.typeTintSoft(type))
      .padding(horizontal = Spacing.Sm, vertical = 4.dp),
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
    Text(
      text = if (labelPrefix != null) "$labelPrefix$label" else label,
      color = tint,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
fun TagChip(
  tag: String,
  count: Int? = null,
  active: Boolean = false,
  removable: Boolean = false,
  onClick: (() -> Unit)? = null,
) {
  val label = if (count != null) "#$tag ($count)" else "#$tag"
  Surface(
    shape = RoundedCornerShape(Radii.Chip),
    color = if (active) BrandColors.PrimarySoft else BrandColors.Background,
    border = BorderStroke(1.dp, if (active) BrandColors.Primary else BrandColors.Border),
    modifier = Modifier
      .heightIn(min = 32.dp)
      .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Spacing.Xs),
      modifier = Modifier.padding(horizontal = Spacing.Md, vertical = 6.dp),
    ) {
      Text(
        text = label,
        color = if (active) BrandColors.Primary else BrandColors.TextMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
      )
      if (removable) {
        Icon(
          imageVector = Icons.Outlined.Close,
          contentDescription = "Remove tag filter $tag",
          tint = if (active) BrandColors.Primary else BrandColors.TextMuted,
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}

@Composable
fun SearchBar(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String = "Search titles, tags, notes, links…",
) {
  Surface(
    shape = RoundedCornerShape(Radii.Button),
    color = BrandColors.Surface,
    border = BorderStroke(1.dp, BrandColors.Border),
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 44.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
      modifier = Modifier.padding(horizontal = Spacing.mdOrDefault()),
    ) {
      Icon(
        imageVector = Icons.Outlined.Search,
        contentDescription = null,
        tint = BrandColors.TextMuted,
        modifier = Modifier.size(18.dp),
      )
      Box(modifier = Modifier.weight(1f).padding(vertical = 10.dp)) {
        if (value.isEmpty()) {
          Text(text = placeholder, color = BrandColors.TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        BasicTextField(
          value = value,
          onValueChange = onValueChange,
          singleLine = true,
          textStyle = TextStyle(color = BrandColors.Text, fontSize = 15.sp),
          cursorBrush = SolidColor(BrandColors.Primary),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = {}),
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (value.isNotEmpty()) {
        IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(36.dp)) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Clear search",
            tint = BrandColors.TextMuted,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

private fun Spacing.mdOrDefault() = Md

@Composable
fun FilterChipsRow(
  selectedType: ItemType?,
  onSelectType: (ItemType?) -> Unit,
  totalCount: Int,
  byType: Map<ItemType, Int>,
) {
  val chips: List<Pair<ItemType?, String>> = listOf(
    null to "All",
    ItemType.SCREENSHOT to "Screenshots",
    ItemType.REEL to "Reels",
    ItemType.YOUTUBE to "YouTube",
    ItemType.NOTE to "Notes",
  )

  Row(
    horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = Spacing.Lg, vertical = Spacing.Xs),
  ) {
    for ((type, label) in chips) {
      val active = selectedType == type
      val count = if (type == null) totalCount else (byType[type] ?: 0)
      Surface(
        shape = RoundedCornerShape(Radii.Chip),
        color = if (active) BrandColors.Primary else BrandColors.Surface,
        border = BorderStroke(1.dp, if (active) BrandColors.Primary else BrandColors.Border),
        modifier = Modifier
          .heightIn(min = 44.dp)
          .clip(RoundedCornerShape(Radii.Chip))
          .clickable { onSelectType(type) },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = Spacing.Md),
        ) {
          Text(
            text = label,
            color = if (active) Color.White else BrandColors.Text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
          Text(
            text = count.toString(),
            color = if (active) Color.White.copy(alpha = 0.85f) else BrandColors.TextMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@Composable
fun KpiTile(
  label: String,
  value: String,
  accentColor: Color = BrandColors.Text,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(Radii.Card),
    color = BrandColors.Surface,
    border = BorderStroke(1.dp, BrandColors.Border),
    shadowElevation = 1.dp,
    modifier = modifier.semantics { contentDescription = "$label: $value" },
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(vertical = Spacing.Md, horizontal = Spacing.Sm),
    ) {
      Text(
        text = value,
        color = accentColor,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun TypeBarChart(
  byType: Map<ItemType, Int>,
  onSelectType: (ItemType) -> Unit,
) {
  val ordered = listOf(ItemType.SCREENSHOT, ItemType.REEL, ItemType.YOUTUBE, ItemType.NOTE)
  val maxTotal = ordered.maxOfOrNull { byType[it] ?: 0 }?.coerceAtLeast(1) ?: 1

  Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
    for (type in ordered) {
      val count = byType[type] ?: 0
      val fraction = (count.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f)
      val label = Formatters.TYPE_LABELS.getValue(type)

      Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 44.dp)
          .clip(RoundedCornerShape(8.dp))
          .clickable { onSelectType(type) }
          .padding(vertical = 4.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.Text)
          Text(text = count.toString(), style = MaterialTheme.typography.bodySmall, fontSize = 13.sp)
        }
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(RoundedCornerShape(Radii.Chip))
            .background(BrandColors.Background),
        ) {
          if (count > 0) {
            Box(
              modifier = Modifier
                .fillMaxWidth(fraction)
                .height(12.dp)
                .clip(RoundedCornerShape(Radii.Chip))
                .background(BrandColors.typeColor(type)),
            )
          }
        }
      }
    }
  }
}

@Composable
fun ItemCard(
  item: Item,
  onDelete: (Item) -> Unit,
  onPressTag: ((String) -> Unit)? = null,
) {
  val context = LocalContext.current
  var confirmDelete by remember { mutableStateOf(false) }
  var viewerOpen by remember { mutableStateOf(false) }

  val redundantTags = when (item.type) {
    ItemType.SCREENSHOT -> setOf("screenshot", "screenshots")
    ItemType.YOUTUBE -> setOf("youtube")
    ItemType.REEL -> setOf("reel", "reels")
    ItemType.NOTE -> setOf("note", "notes")
  }
  val showTagChip = item.tag.isNotBlank() && item.tag.trim().lowercase() !in redundantTags

  val noteUrl = remember(item.type, item.content) {
    if (item.type == ItemType.NOTE) UrlNormalizer.extractFirstUrl(item.content) else null
  }
  val linkHost = remember(item.type, item.content) {
    if (item.type == ItemType.YOUTUBE || item.type == ItemType.REEL) {
      UrlNormalizer.getHostname(item.content) ?: item.content
    } else {
      null
    }
  }

  val openUrl: (String) -> Unit = { url ->
    val parsed = Uri.parse(url)
    if (ShareUriGuard.isSafeWebUrl(parsed.scheme)) {
      runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, parsed))
      }.onFailure {
        Toast.makeText(context, "Failed to open link", Toast.LENGTH_SHORT).show()
      }
    } else {
      Toast.makeText(context, "Unsupported link scheme", Toast.LENGTH_SHORT).show()
    }
  }

  Surface(
    shape = RoundedCornerShape(Radii.Card),
    color = BrandColors.Surface,
    border = BorderStroke(1.dp, BrandColors.Border),
    shadowElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(Spacing.Md),
      modifier = Modifier.padding(Spacing.Lg),
    ) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          TypeBadge(type = item.type)
          if (showTagChip) {
            TagChip(
              tag = item.tag,
              onClick = onPressTag?.let { cb -> { cb(item.tag) } },
            )
          }
        }
        Spacer(Modifier.width(Spacing.Sm))
        Text(
          text = Formatters.formatRelativeTime(item.createdAt),
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Text(
        text = item.title,
        style = MaterialTheme.typography.titleMedium,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      when (item.type) {
        ItemType.SCREENSHOT -> {
          AsyncImage(
            model = item.content,
            contentDescription = "Screenshot ${item.title}",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(Radii.Button))
              .background(BrandColors.Background)
              .clickable { viewerOpen = true },
          )
        }

        ItemType.YOUTUBE, ItemType.REEL -> {
          LinkActionRow(
            hostLabel = linkHost.orEmpty(),
            onOpen = { openUrl(item.content) },
          )
        }

        ItemType.NOTE -> {
          Text(
            text = item.content,
            style = MaterialTheme.typography.bodyLarge,
            color = BrandColors.TextMuted,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
          )
          if (noteUrl != null) {
            LinkActionRow(
              hostLabel = UrlNormalizer.getHostname(noteUrl) ?: noteUrl,
              onOpen = { openUrl(noteUrl) },
            )
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        val sourceLabel = when (item.source) {
          ItemSource.MANUAL -> "Manual"
          ItemSource.SHARE_SHEET -> "Shared"
          ItemSource.AUTO_SCREENSHOT -> "Auto sync"
        }
        Text(text = sourceLabel, style = MaterialTheme.typography.bodySmall)
        IconButton(onClick = { confirmDelete = true }, modifier = Modifier.size(44.dp)) {
          Icon(
            imageVector = Icons.Outlined.DeleteOutline,
            contentDescription = "Delete ${item.title}",
            tint = BrandColors.TextMuted,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }

  if (confirmDelete) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Delete item") },
      text = { Text("Delete this item? This can't be undone.") },
      confirmButton = {
        TextButton(onClick = {
          confirmDelete = false
          onDelete(item)
        }) {
          Text("Delete", color = BrandColors.Danger)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) {
          Text("Cancel")
        }
      },
    )
  }

  if (viewerOpen) {
    Dialog(
      onDismissRequest = { viewerOpen = false },
      properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Lg, vertical = Spacing.Sm),
        ) {
          Text(
            text = item.title,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { viewerOpen = false }) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = "Close full screen viewer",
              tint = Color.White,
            )
          }
        }
        AsyncImage(
          model = item.content,
          contentDescription = item.title,
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun LinkActionRow(
  hostLabel: String,
  onOpen: () -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = hostLabel,
      style = MaterialTheme.typography.bodySmall,
      fontSize = 13.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    Spacer(Modifier.width(Spacing.Sm))
    Surface(
      shape = RoundedCornerShape(Radii.Button),
      color = BrandColors.PrimarySoft,
      modifier = Modifier
        .heightIn(min = 44.dp)
        .clip(RoundedCornerShape(Radii.Button))
        .clickable(onClick = onOpen),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = Spacing.Md),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
          contentDescription = null,
          tint = BrandColors.Primary,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = "Open link",
          color = BrandColors.Primary,
          fontSize = 13.sp,
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
fun EmptyState(
  hasActiveFilters: Boolean,
  onClearFilters: () -> Unit,
  showScreenshotCta: Boolean,
  onEnableScreenshotSync: () -> Unit,
  onOpenCapture: () -> Unit,
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = Spacing.Xl, vertical = 36.dp),
  ) {
    EmptyIconCircle(
      icon = if (hasActiveFilters) Icons.Outlined.Search else Icons.Outlined.AutoAwesome,
    )
    Spacer(Modifier.height(Spacing.Md))
    if (hasActiveFilters) {
      Text("No matches", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
      Spacer(Modifier.height(Spacing.Xs))
      Text(
        text = "No saved items match your current search or filters.",
        style = MaterialTheme.typography.bodyLarge,
        color = BrandColors.TextMuted,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(Spacing.Lg))
      Button(
        onClick = onClearFilters,
        shape = RoundedCornerShape(Radii.Button),
        contentPadding = PaddingValues(horizontal = Spacing.Lg, vertical = 12.dp),
      ) {
        Text("Clear filters", fontWeight = FontWeight.SemiBold)
      }
    } else {
      Text(
        text = "Your Second Brain is empty",
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(Spacing.Xs))
      Text(
        text = "Save things without friction using any of these three paths:",
        style = MaterialTheme.typography.bodyLarge,
        color = BrandColors.TextMuted,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(Spacing.Md))
      Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm), modifier = Modifier.fillMaxWidth()) {
        Text(
          "1. Share YouTube links, Instagram Reels, text, or images directly from the OS share sheet.",
          style = MaterialTheme.typography.bodySmall,
          fontSize = 13.sp,
          lineHeight = 19.sp,
        )
        Text(
          "2. Turn on automatic screenshot sync to capture new screenshots automatically.",
          style = MaterialTheme.typography.bodySmall,
          fontSize = 13.sp,
          lineHeight = 19.sp,
        )
        Text(
          "3. Tap + Capture below to paste a link, write a note, or pick an image.",
          style = MaterialTheme.typography.bodySmall,
          fontSize = 13.sp,
          lineHeight = 19.sp,
        )
      }
      Spacer(Modifier.height(Spacing.Lg))
      if (showScreenshotCta) {
        Button(
          onClick = onEnableScreenshotSync,
          shape = RoundedCornerShape(Radii.Button),
          colors = ButtonDefaults.buttonColors(
            containerColor = BrandColors.PrimarySoft,
            contentColor = BrandColors.Primary,
          ),
          modifier = Modifier.heightIn(min = 44.dp),
        ) {
          Icon(Icons.Outlined.Collections, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Turn on screenshot sync", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(Spacing.Sm))
      }
      Button(
        onClick = onOpenCapture,
        shape = RoundedCornerShape(Radii.Button),
        modifier = Modifier.heightIn(min = 44.dp),
      ) {
        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Capture something", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun EmptyIconCircle(icon: ImageVector) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(56.dp)
      .clip(CircleShape)
      .background(BrandColors.PrimarySoft),
  ) {
    Icon(imageVector = icon, contentDescription = null, tint = BrandColors.Primary, modifier = Modifier.size(28.dp))
  }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

fun openAppPermissionSettings(context: Context) {
  val intent = Intent(
    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
    Uri.fromParts("package", context.packageName, null),
  )
  context.startActivity(intent)
}

@Composable
fun PhotoPermissionRationaleDialog(
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Photo access for screenshots") },
    text = {
      Text(
        "Second Brain reads new screenshots from MediaStore to import them automatically. " +
          "You can grant full photo access or select specific photos.",
      )
    },
    confirmButton = {
      TextButton(onClick = onConfirm) {
        Text("Continue", fontWeight = FontWeight.SemiBold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Not now")
      }
    },
  )
}
