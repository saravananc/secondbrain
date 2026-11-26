package com.secondbrain.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.secondbrain.app.domain.model.ItemType

object BrandColors {
  val Primary = Color(0xFF4F46E5)
  val PrimaryPressed = Color(0xFF4338CA)
  val PrimarySoft = Color(0xFFEEF2FF)
  val Background = Color(0xFFF7F7FB)
  val Surface = Color(0xFFFFFFFF)
  val Border = Color(0xFFE6E6EF)
  val Text = Color(0xFF111827)
  val TextMuted = Color(0xFF6B7280)
  val Success = Color(0xFF16A34A)
  val SuccessSoft = Color(0xFFDCFCE7)
  val Danger = Color(0xFFDC2626)
  val DangerSoft = Color(0xFFFEE2E2)

  fun typeColor(type: ItemType): Color = when (type) {
    ItemType.YOUTUBE -> Color(0xFFEF4444)
    ItemType.REEL -> Color(0xFFD946EF)
    ItemType.SCREENSHOT -> Color(0xFF0EA5E9)
    ItemType.NOTE -> Color(0xFFF59E0B)
  }

  fun typeTintSoft(type: ItemType): Color = typeColor(type).copy(alpha = 0.12f)
}

object Spacing {
  val Xs = 4.dp
  val Sm = 8.dp
  val Md = 12.dp
  val Lg = 16.dp
  val Xl = 20.dp
  val Xxl = 24.dp
}

object Radii {
  val Card = 16.dp
  val Button = 12.dp
  val Chip = 999.dp
}

private val LightColors = lightColorScheme(
  primary = BrandColors.Primary,
  onPrimary = Color.White,
  primaryContainer = BrandColors.PrimarySoft,
  onPrimaryContainer = BrandColors.Primary,
  background = BrandColors.Background,
  onBackground = BrandColors.Text,
  surface = BrandColors.Surface,
  onSurface = BrandColors.Text,
  surfaceVariant = BrandColors.Background,
  onSurfaceVariant = BrandColors.TextMuted,
  outline = BrandColors.Border,
  error = BrandColors.Danger,
  onError = Color.White,
)

private val AppTypography = Typography(
  headlineMedium = TextStyle(
    fontSize = 28.sp,
    fontWeight = FontWeight.Bold,
    lineHeight = 34.sp,
    color = BrandColors.Text,
  ),
  titleMedium = TextStyle(
    fontSize = 17.sp,
    fontWeight = FontWeight.SemiBold,
    lineHeight = 22.sp,
    color = BrandColors.Text,
  ),
  bodyLarge = TextStyle(
    fontSize = 15.sp,
    fontWeight = FontWeight.Normal,
    lineHeight = 21.sp,
    color = BrandColors.Text,
  ),
  bodySmall = TextStyle(
    fontSize = 12.sp,
    fontWeight = FontWeight.Medium,
    lineHeight = 16.sp,
    color = BrandColors.TextMuted,
  ),
)

@Composable
fun SecondBrainTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = LightColors,
    typography = AppTypography,
    content = content,
  )
}
