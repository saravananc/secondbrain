package com.secondbrain.app.ui.capture

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.secondbrain.app.ui.components.TypeBadge
import com.secondbrain.app.ui.theme.BrandColors
import com.secondbrain.app.ui.theme.Radii
import com.secondbrain.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
  viewModel: CaptureViewModel,
  onBack: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val state by viewModel.uiState.collectAsStateWithLifecycle()

  // Android Photo Picker requires ZERO storage permissions
  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    viewModel.onImagePicked(uri)
  }

  val fieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = BrandColors.Surface,
    unfocusedContainerColor = BrandColors.Surface,
    focusedBorderColor = BrandColors.Primary,
    unfocusedBorderColor = BrandColors.Border,
  )

  Scaffold(
    containerColor = BrandColors.Background,
    topBar = {
      TopAppBar(
        title = { Text("Capture", fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = BrandColors.Surface,
          titleContentColor = BrandColors.Text,
        ),
      )
    },
  ) { innerPadding ->
    Column(
      verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(Spacing.Lg),
    ) {
      // Segmented mode toggle
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(Radii.Button))
          .background(BrandColors.Border)
          .padding(3.dp),
      ) {
        ModeSegment(
          label = "Link / Note",
          selected = state.mode == CaptureMode.TEXT,
          onClick = { viewModel.selectMode(CaptureMode.TEXT) },
          modifier = Modifier.weight(1f),
        )
        ModeSegment(
          label = "Image",
          selected = state.mode == CaptureMode.IMAGE,
          onClick = { viewModel.selectMode(CaptureMode.IMAGE) },
          modifier = Modifier.weight(1f),
        )
      }

      if (state.mode == CaptureMode.TEXT) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Content", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BrandColors.Text)
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                  val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  val clipText = clipboard.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)
                    ?.coerceToText(context)
                    ?.toString()
                    .orEmpty()
                  if (clipText.isBlank()) {
                    onShowMessage("Clipboard is empty")
                  } else {
                    viewModel.onTextChange(clipText)
                  }
                }
                .padding(horizontal = Spacing.Sm, vertical = 6.dp),
            ) {
              Icon(
                Icons.Outlined.ContentPaste,
                contentDescription = null,
                tint = BrandColors.Primary,
                modifier = Modifier.size(15.dp),
              )
              Text(
                "Paste from clipboard",
                color = BrandColors.Primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          OutlinedTextField(
            value = state.text,
            onValueChange = viewModel::onTextChange,
            placeholder = { Text("Paste a YouTube link, Instagram Reel, URL, or write a note…") },
            minLines = 4,
            colors = fieldColors,
            shape = RoundedCornerShape(Radii.Button),
            modifier = Modifier.fillMaxWidth(),
          )

          if (state.text.trim().isNotEmpty()) {
            TypeBadge(type = state.detectedType, labelPrefix = "Detected: ")
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
          Surface(
            shape = RoundedCornerShape(Radii.Button),
            color = BrandColors.PrimarySoft,
            border = BorderStroke(1.dp, BrandColors.Primary),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 56.dp)
              .clip(RoundedCornerShape(Radii.Button))
              .clickable {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
              },
          ) {
            Row(
              horizontalArrangement = Arrangement.Center,
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(Spacing.Md),
            ) {
              Icon(Icons.Outlined.Image, contentDescription = null, tint = BrandColors.Primary)
              Spacer(Modifier.width(Spacing.Sm))
              Text(
                text = if (state.pickedImageUri != null) "Choose a different image" else "Pick image from photos",
                color = BrandColors.Primary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }

          if (state.pickedImageUri != null) {
            AsyncImage(
              model = state.pickedImageUri,
              contentDescription = "Selected image preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(Radii.Button))
                .background(BrandColors.Surface),
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text("Title (optional)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BrandColors.Text)
        OutlinedTextField(
          value = state.title,
          onValueChange = viewModel::onTitleChange,
          placeholder = { Text("Auto-filled from content") },
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(Radii.Button),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
        Text("Tag (optional)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = BrandColors.Text)
        OutlinedTextField(
          value = state.tag,
          onValueChange = viewModel::onTagChange,
          placeholder = { Text("e.g. Ideas, Work, Receipts") },
          singleLine = true,
          colors = fieldColors,
          shape = RoundedCornerShape(Radii.Button),
          modifier = Modifier.fillMaxWidth(),
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Md),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onBack,
          shape = RoundedCornerShape(Radii.Button),
          border = BorderStroke(1.dp, BrandColors.Border),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
        ) {
          Text("Cancel", color = BrandColors.Text, fontWeight = FontWeight.SemiBold)
        }

        Button(
          onClick = {
            viewModel.save { message, success ->
              onShowMessage(message)
              if (success) onBack()
            }
          },
          enabled = state.isValid && !state.saving,
          shape = RoundedCornerShape(Radii.Button),
          modifier = Modifier
            .weight(2f)
            .heightIn(min = 48.dp),
        ) {
          Text(
            text = if (state.saving) "Saving…" else "Save",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
          )
        }
      }
    }
  }
}

@Composable
private fun ModeSegment(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .heightIn(min = 40.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(if (selected) BrandColors.Surface else Color.Transparent)
      .clickable(onClick = onClick),
  ) {
    Text(
      text = label,
      color = if (selected) BrandColors.Text else BrandColors.TextMuted,
      fontSize = 14.sp,
      fontWeight = FontWeight.SemiBold,
    )
  }
}
