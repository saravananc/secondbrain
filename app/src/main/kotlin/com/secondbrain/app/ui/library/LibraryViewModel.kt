package com.secondbrain.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.secondbrain.app.AppContainer
import com.secondbrain.app.data.media.PhotoPermissionState
import com.secondbrain.app.data.media.ScreenshotSyncManager
import com.secondbrain.app.data.media.ScreenshotSyncResult
import com.secondbrain.app.data.repository.ItemsRepository
import com.secondbrain.app.domain.model.Item
import com.secondbrain.app.domain.model.ItemType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
  val items: List<Item> = emptyList(),
  val totalCount: Int = 0,
  val byType: Map<ItemType, Int> = emptyMap(),
  val searchInput: String = "",
  val selectedType: ItemType? = null,
  val selectedTag: String? = null,
  val syncActive: Boolean = false,
  val refreshing: Boolean = false,
  val hasMore: Boolean = false,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LibraryViewModel(
  private val repository: ItemsRepository,
  private val syncManager: ScreenshotSyncManager,
  private val settingsStore: com.secondbrain.app.data.local.SettingsStore,
) : ViewModel() {

  private val searchInput = MutableStateFlow("")
  private val selectedType = MutableStateFlow<ItemType?>(null)
  private val selectedTag = MutableStateFlow<String?>(null)
  private val pageLimit = MutableStateFlow(PAGE_SIZE)
  private val refreshing = MutableStateFlow(false)
  private val permissionGranted = MutableStateFlow(syncManager.hasReadablePhotoAccess())

  private data class QueryParams(
    val type: ItemType?,
    val tag: String?,
    val search: String,
    val limit: Int,
  )

  private val queryParams = combine(
    selectedType,
    selectedTag,
    searchInput.debounce(200),
    pageLimit,
  ) { type, tag, search, limit ->
    QueryParams(type = type, tag = tag, search = search.trim(), limit = limit)
  }

  private val itemsFlow = queryParams.flatMapLatest { q ->
    repository.observeItems(
      type = q.type,
      tag = q.tag,
      search = q.search.ifEmpty { null },
      limit = q.limit,
    )
  }

  val uiState: StateFlow<LibraryUiState> = combine(
    itemsFlow,
    repository.observeTypeCounts(),
    searchInput,
    selectedType,
    selectedTag,
    settingsStore.autoScreenshotEnabled,
    permissionGranted,
    refreshing,
    pageLimit,
  ) { values ->
    @Suppress("UNCHECKED_CAST")
    val items = values[0] as List<Item>
    @Suppress("UNCHECKED_CAST")
    val counts = values[1] as Pair<Int, Map<ItemType, Int>>
    val search = values[2] as String
    val type = values[3] as ItemType?
    val tag = values[4] as String?
    val autoEnabled = values[5] as Boolean
    val hasPerm = values[6] as Boolean
    val isRefreshing = values[7] as Boolean
    val limit = values[8] as Int

    LibraryUiState(
      items = items,
      totalCount = counts.first,
      byType = counts.second,
      searchInput = search,
      selectedType = type,
      selectedTag = tag,
      syncActive = autoEnabled && hasPerm,
      refreshing = isRefreshing,
      hasMore = items.size >= limit,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = LibraryUiState(),
  )

  fun refreshPermissionState() {
    permissionGranted.value = syncManager.hasReadablePhotoAccess()
  }

  fun onSearchChange(value: String) {
    searchInput.value = value
    pageLimit.value = PAGE_SIZE
  }

  fun onSelectType(type: ItemType?) {
    selectedType.value = type
    pageLimit.value = PAGE_SIZE
  }

  fun onSelectTag(tag: String?) {
    selectedTag.value = tag
    pageLimit.value = PAGE_SIZE
  }

  fun applyFilterFromInsights(type: ItemType?, tag: String?) {
    if (tag != null) {
      selectedTag.value = tag
      selectedType.value = null
    } else if (type != null) {
      selectedType.value = type
      selectedTag.value = null
    }
    pageLimit.value = PAGE_SIZE
  }

  fun clearFilters() {
    searchInput.value = ""
    selectedType.value = null
    selectedTag.value = null
    pageLimit.value = PAGE_SIZE
  }

  fun loadMore() {
    if (uiState.value.hasMore) {
      pageLimit.value += PAGE_SIZE
    }
  }

  fun deleteItem(item: Item, onDeleted: () -> Unit) {
    viewModelScope.launch {
      repository.deleteItem(item.id)
      onDeleted()
    }
  }

  fun syncNow(onResult: (ScreenshotSyncResult) -> Unit) {
    if (refreshing.value) return
    viewModelScope.launch {
      refreshing.value = true
      try {
        refreshPermissionState()
        val result = syncManager.syncScreenshots()
        onResult(result)
      } finally {
        refreshing.value = false
      }
    }
  }

  fun onPermissionPromptResult(onResult: (ScreenshotSyncResult, PhotoPermissionState) -> Unit) {
    viewModelScope.launch {
      val state = syncManager.getPhotoPermissionState()
      permissionGranted.value = state != PhotoPermissionState.DENIED
      if (state != PhotoPermissionState.DENIED) {
        settingsStore.setAutoScreenshotEnabled(true)
        val result = syncManager.syncScreenshots()
        onResult(result, state)
      } else {
        settingsStore.setAutoScreenshotEnabled(false)
        onResult(ScreenshotSyncResult(skippedNoPermission = true), state)
      }
    }
  }

  companion object {
    private const val PAGE_SIZE = 50

    fun factory(container: AppContainer): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          LibraryViewModel(
            repository = container.repository,
            syncManager = container.screenshotSyncManager,
            settingsStore = container.settingsStore,
          ) as T
      }
  }
}
