package com.secondbrain.app.ui.insights

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.secondbrain.app.domain.format.Formatters
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.ui.components.ItemCard
import com.secondbrain.app.ui.components.KpiTile
import com.secondbrain.app.ui.components.TagChip
import com.secondbrain.app.ui.components.TypeBarChart
import com.secondbrain.app.ui.theme.BrandColors
import com.secondbrain.app.ui.theme.Radii
import com.secondbrain.app.ui.theme.Spacing

private val QUICK_PROMPTS = listOf(
  "Recent YouTube saves",
  "Top YouTube saves",
  "Recent notes",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
  viewModel: InsightsViewModel,
  onOpenTagInLibrary: (String) -> Unit,
  onOpenTypeInLibrary: (ItemType) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val summary = state.summary
  val smartInsight = Formatters.buildSmartInsight(summary)
  val topCategoryLabel = summary.topType?.let { Formatters.TYPE_LABELS[it] } ?: "—"

  Column(
    verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
    modifier = modifier
      .fillMaxSize()
      .background(BrandColors.Background)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = Spacing.Lg)
      .padding(top = Spacing.Md, bottom = Spacing.Xxl),
  ) {
    Text(text = "Brain & Report", style = MaterialTheme.typography.headlineMedium)

    // Section 1: Ask your Second Brain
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
        Text(text = "Ask your Second Brain", style = MaterialTheme.typography.titleMedium)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            shape = RoundedCornerShape(Radii.Button),
            color = BrandColors.Background,
            border = BorderStroke(1.dp, BrandColors.Border),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 44.dp),
          ) {
            Box(
              contentAlignment = Alignment.CenterStart,
              modifier = Modifier.padding(horizontal = Spacing.Md, vertical = 10.dp),
            ) {
              if (state.question.isEmpty()) {
                Text(
                  text = "Ask about your saved videos, notes, or tags…",
                  color = BrandColors.TextMuted,
                  fontSize = 15.sp,
                  maxLines = 1,
                )
              }
              BasicTextField(
                value = state.question,
                onValueChange = viewModel::onQuestionChange,
                singleLine = true,
                textStyle = TextStyle(color = BrandColors.Text, fontSize = 15.sp),
                cursorBrush = SolidColor(BrandColors.Primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { viewModel.runQuery() }),
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }

          val canSend = !state.asking && state.question.trim().isNotEmpty()
          Surface(
            shape = RoundedCornerShape(Radii.Button),
            color = BrandColors.Primary.copy(alpha = if (canSend) 1f else 0.45f),
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(Radii.Button))
              .clickable(enabled = canSend) { viewModel.runQuery() },
          ) {
            Box(contentAlignment = Alignment.Center) {
              if (state.asking) {
                CircularProgressIndicator(
                  color = Color.White,
                  strokeWidth = 2.dp,
                  modifier = Modifier.size(18.dp),
                )
              } else {
                Icon(
                  imageVector = Icons.Outlined.ArrowUpward,
                  contentDescription = "Submit question",
                  tint = Color.White,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        ) {
          for (prompt in QUICK_PROMPTS) {
            Surface(
              shape = RoundedCornerShape(Radii.Chip),
              color = BrandColors.PrimarySoft,
              modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(RoundedCornerShape(Radii.Chip))
                .clickable { viewModel.runQuery(prompt) },
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = Spacing.Md)) {
                Text(
                  text = prompt,
                  color = BrandColors.Primary,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }

        state.answer?.let { ans ->
          Column(verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
            Surface(
              shape = RoundedCornerShape(Radii.Button),
              color = BrandColors.PrimarySoft,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(Spacing.Md),
              ) {
                Icon(
                  imageVector = Icons.Outlined.AutoAwesome,
                  contentDescription = null,
                  tint = BrandColors.Primary,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = ans.summary,
                  style = MaterialTheme.typography.bodyLarge,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Medium,
                  modifier = Modifier.weight(1f),
                )
              }
            }

            for (item in ans.items) {
              ItemCard(
                item = item,
                onDelete = { target ->
                  viewModel.deleteAnswerItem(target) { onShowMessage("Deleted") }
                },
                onPressTag = onOpenTagInLibrary,
              )
            }
          }
        }
      }
    }

    // Section 2: Report
    Text(text = "Report", style = MaterialTheme.typography.titleMedium)

    Row(
      horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
      modifier = Modifier.fillMaxWidth(),
    ) {
      KpiTile(
        label = "Total Saved",
        value = summary.total.toString(),
        modifier = Modifier.weight(1f),
      )
      KpiTile(
        label = "Saved This Week",
        value = summary.last7Days.toString(),
        accentColor = BrandColors.Primary,
        modifier = Modifier.weight(1f),
      )
      KpiTile(
        label = "Top Category",
        value = topCategoryLabel,
        accentColor = summary.topType?.let { BrandColors.typeColor(it) } ?: BrandColors.TextMuted,
        modifier = Modifier.weight(1f),
      )
    }

    Surface(
      shape = RoundedCornerShape(Radii.Card),
      color = BrandColors.Surface,
      border = BorderStroke(1.dp, BrandColors.Border),
      shadowElevation = 1.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text = smartInsight,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(Spacing.Lg),
      )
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
        Text("Breakdown by type", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.Text)
        TypeBarChart(byType = summary.byType, onSelectType = onOpenTypeInLibrary)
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
        Text("Top tags", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = BrandColors.Text)
        if (summary.topTags.isEmpty()) {
          Text("No tags yet.", style = MaterialTheme.typography.bodyLarge, color = BrandColors.TextMuted)
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.Sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.Sm),
          ) {
            for (tagItem in summary.topTags) {
              TagChip(
                tag = tagItem.tag,
                count = tagItem.count,
                onClick = { onOpenTagInLibrary(tagItem.tag) },
              )
            }
          }
        }
      }
    }

    Button(
      onClick = {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(
          ClipData.newPlainText("Second Brain Report", Formatters.formatSummaryReport(summary)),
        )
        onShowMessage("Report copied")
      },
      shape = RoundedCornerShape(Radii.Button),
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp),
    ) {
      Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(Spacing.Sm))
      Text("Copy Summary Report", fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
  }
}
