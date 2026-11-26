package com.secondbrain.app.ui.capture

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.secondbrain.app.AppContainer
import com.secondbrain.app.data.media.MediaStorage
import com.secondbrain.app.data.repository.ItemsRepository
import com.secondbrain.app.domain.classify.ClassifyInput
import com.secondbrain.app.domain.classify.ItemClassifier
import com.secondbrain.app.domain.model.ItemSource
import com.secondbrain.app.domain.model.ItemType
import com.secondbrain.app.domain.model.NewItem
import com.secondbrain.app.worker.YouTubeEnrichWorker
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CaptureMode { TEXT, IMAGE }

data class CaptureUiState(
  val mode: CaptureMode = CaptureMode.TEXT,
  val text: String = "",
  val pickedImageUri: Uri? = null,
  val detectedType: ItemType = ItemType.NOTE,
  val title: String = "",
  val tag: String = "",
  val titleDirty: Boolean = false,
  val saving: Boolean = false,
) {
  val isValid: Boolean
    get() = if (mode == CaptureMode.TEXT) text.trim().isNotEmpty() else pickedImageUri != null
}

@OptIn(FlowPreview::class)
class CaptureViewModel(
  private val appContext: Context,
  private val repository: ItemsRepository,
  private val mediaStorage: MediaStorage,
) : ViewModel() {

  private val _uiState = MutableStateFlow(CaptureUiState())
  val uiState: StateFlow<CaptureUiState> = _uiState.asStateFlow()

  private val textInputFlow = MutableStateFlow("")

  init {
    viewModelScope.launch {
      textInputFlow.debounce(300).collectLatest { raw ->
        val state = _uiState.value
        if (state.mode != CaptureMode.TEXT) return@collectLatest
        if (raw.trim().isEmpty()) {
          _uiState.update { curr ->
            curr.copy(
              detectedType = ItemType.NOTE,
              title = if (!curr.titleDirty) "" else curr.title,
            )
          }
          return@collectLatest
        }
        val res = ItemClassifier.classify(ClassifyInput(text = raw, isManual = true))
        _uiState.update { curr ->
          curr.copy(
            detectedType = res.type,
            title = if (!curr.titleDirty) res.title else curr.title,
          )
        }
      }
    }
  }

  fun selectMode(mode: CaptureMode) {
    _uiState.update { curr ->
      if (mode == CaptureMode.IMAGE) {
        val autoTitle = if (!curr.titleDirty && curr.pickedImageUri != null) {
          ItemClassifier.classify(ClassifyInput(imageUri = curr.pickedImageUri.toString())).title
        } else {
          curr.title
        }
        curr.copy(mode = mode, detectedType = ItemType.SCREENSHOT, title = autoTitle)
      } else {
        val trimmed = curr.text.trim()
        val res = ItemClassifier.classify(ClassifyInput(text = curr.text, isManual = true))
        curr.copy(
          mode = mode,
          detectedType = if (trimmed.isNotEmpty()) res.type else ItemType.NOTE,
          title = if (!curr.titleDirty) (if (trimmed.isNotEmpty()) res.title else "") else curr.title,
        )
      }
    }
  }

  fun onTextChange(value: String) {
    _uiState.update { it.copy(text = value) }
    textInputFlow.value = value
  }

  fun onTitleChange(value: String) {
    _uiState.update { it.copy(title = value, titleDirty = true) }
  }

  fun onTagChange(value: String) {
    _uiState.update { it.copy(tag = value) }
  }

  fun onImagePicked(uri: Uri?) {
    if (uri == null) return
    val res = ItemClassifier.classify(ClassifyInput(imageUri = uri.toString()))
    _uiState.update { curr ->
      curr.copy(
        pickedImageUri = uri,
        detectedType = ItemType.SCREENSHOT,
        title = if (!curr.titleDirty) res.title else curr.title,
      )
    }
  }

  fun save(onDone: (message: String, success: Boolean) -> Unit) {
    val state = _uiState.value
    if (!state.isValid || state.saving) return

    viewModelScope.launch {
      _uiState.update { it.copy(saving = true) }
      try {
        val normalizedTag = state.tag.trim().replace(Regex("^#+"), "")

        if (state.mode == CaptureMode.IMAGE && state.pickedImageUri != null) {
          val localUri = mediaStorage.importImage(state.pickedImageUri)
          val res = ItemClassifier.classify(ClassifyInput(imageUri = localUri))
          repository.addItem(
            NewItem(
              type = ItemType.SCREENSHOT,
              title = state.title.trim().ifEmpty { res.title },
              content = localUri,
              tag = normalizedTag,
              source = ItemSource.MANUAL,
              sourceRef = null,
            ),
          )
          onDone("Saved", true)
          return@launch
        }

        val res = ItemClassifier.classify(ClassifyInput(text = state.text, isManual = true))
        val result = repository.addItem(
          NewItem(
            type = res.type,
            title = state.title.trim().ifEmpty { res.title },
            content = res.content,
            tag = normalizedTag,
            source = ItemSource.MANUAL,
            sourceRef = res.sourceRef,
          ),
        )
        if (!result.duplicate && result.item.type == ItemType.YOUTUBE) {
          YouTubeEnrichWorker.enqueue(appContext, result.item.id, result.item.content)
        }
        val msg = if (result.duplicate) "Already in your Second Brain" else "Saved"
        onDone(msg, true)
      } catch (_: Exception) {
        onDone("Couldn't save — try again", false)
      } finally {
        _uiState.update { it.copy(saving = false) }
      }
    }
  }

  companion object {
    fun factory(container: AppContainer, appContext: Context): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          CaptureViewModel(
            appContext = appContext.applicationContext,
            repository = container.repository,
            mediaStorage = container.mediaStorage,
          ) as T
      }
  }
}
