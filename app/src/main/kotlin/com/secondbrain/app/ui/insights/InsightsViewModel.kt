package com.secondbrain.app.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.secondbrain.app.AppContainer
import com.secondbrain.app.data.repository.ItemsRepository
import com.secondbrain.app.domain.model.AnalyticsSummary
import com.secondbrain.app.domain.model.BrainAnswer
import com.secondbrain.app.domain.model.BrainEngine
import com.secondbrain.app.domain.model.Item
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InsightsUiState(
  val summary: AnalyticsSummary = AnalyticsSummary(),
  val question: String = "",
  val asking: Boolean = false,
  val answer: BrainAnswer? = null,
)

class InsightsViewModel(
  private val repository: ItemsRepository,
  private val brainEngine: BrainEngine,
) : ViewModel() {

  private val question = MutableStateFlow("")
  private val asking = MutableStateFlow(false)
  private val answer = MutableStateFlow<BrainAnswer?>(null)

  val uiState: StateFlow<InsightsUiState> = combine(
    repository.observeAnalyticsSummary(),
    question,
    asking,
    answer,
  ) { summary, q, isAsking, currentAnswer ->
    InsightsUiState(
      summary = summary,
      question = q,
      asking = isAsking,
      answer = currentAnswer,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = InsightsUiState(),
  )

  fun onQuestionChange(value: String) {
    question.value = value
  }

  fun runQuery(prompt: String = question.value) {
    val trimmed = prompt.trim()
    if (trimmed.isEmpty() || asking.value) return
    question.value = prompt
    viewModelScope.launch {
      asking.value = true
      try {
        answer.value = brainEngine.ask(trimmed)
      } finally {
        asking.value = false
      }
    }
  }

  fun deleteAnswerItem(target: Item, onDeleted: () -> Unit) {
    viewModelScope.launch {
      repository.deleteItem(target.id)
      answer.value = answer.value?.let { curr ->
        curr.copy(items = curr.items.filterNot { it.id == target.id })
      }
      onDeleted()
    }
  }

  companion object {
    fun factory(container: AppContainer): ViewModelProvider.Factory =
      object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
          InsightsViewModel(
            repository = container.repository,
            brainEngine = container.brainEngine,
          ) as T
      }
  }
}
