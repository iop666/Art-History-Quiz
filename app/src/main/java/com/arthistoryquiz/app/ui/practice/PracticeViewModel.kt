package com.arthistoryquiz.app.ui.practice

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arthistoryquiz.app.data.QuizRepository
import com.arthistoryquiz.app.data.SettingsRepository
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

data class PracticeUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val sessionId: String = "",
    val sessionTitle: String = "",
    val sessionSubtitle: String = "",
    val mode: String = "",
    val questions: List<Question> = emptyList(),
    val currentIndex: Int = 0,
    val displayOptions: List<QuestionOption> = emptyList(),
    val selected: Set<String> = emptySet(),
    val submitted: Boolean = false,
    val isCorrect: Boolean? = null,
    val favorite: Boolean = false,
    val correctCount: Int = 0,
    val answeredCount: Int = 0,
) {
    val currentQuestion: Question? get() = questions.getOrNull(currentIndex)
    val total: Int get() = questions.size
    val isLastQuestion: Boolean get() = currentIndex >= questions.lastIndex
    val progress: Float get() = if (total == 0) 0f else answeredCount.toFloat() / total.toFloat()
    val canSubmit: Boolean get() = selected.isNotEmpty() && !submitted
}

sealed interface PracticeEvent {
    data class Feedback(val correct: Boolean) : PracticeEvent
    data class OpenResult(val sessionId: String) : PracticeEvent
    data object Close : PracticeEvent
}

class PracticeViewModel(
    private val repository: QuizRepository,
    private val settingsRepository: SettingsRepository,
    private val sessionId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(PracticeUiState(sessionId = sessionId))
    val state: StateFlow<PracticeUiState> = _state.asStateFlow()

    private val _events = Channel<PracticeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _settings = MutableStateFlow(UserSettings())
    private var questionStartedAt: Long = SystemClock.elapsedRealtime()
    private var autoNextJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { _settings.value = it }
        }
        loadSession()
    }

    private fun loadSession() {
        val data = repository.data.value
        val session = data.sessions.firstOrNull { it.id == sessionId }
        if (session == null) {
            _state.value = _state.value.copy(loading = false, missing = true)
            return
        }
        val questions = session.questionUids.mapNotNull { uid -> data.questions.firstOrNull { it.uid == uid } }
        if (questions.isEmpty()) {
            _state.value = _state.value.copy(loading = false, missing = true, sessionTitle = session.title)
            return
        }
        if (session.status == PracticeSession.STATUS_COMPLETED || session.currentIndex >= questions.size) {
            viewModelScope.launch {
                if (session.status != PracticeSession.STATUS_COMPLETED) repository.completeSession(session.id)
                _events.send(PracticeEvent.OpenResult(session.id))
            }
            return
        }
        val index = session.currentIndex.coerceIn(0, questions.lastIndex)
        _state.value = PracticeUiState(
            loading = false,
            sessionId = session.id,
            sessionTitle = session.title,
            sessionSubtitle = session.subtitle,
            mode = session.mode,
            questions = questions,
            correctCount = session.correctCount,
            answeredCount = session.currentIndex,
        )
        prepareQuestion(index)
    }

    private fun prepareQuestion(index: Int) {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        val question = current.questions.getOrNull(index) ?: return
        val displayOptions = buildDisplayOptions(question, current.sessionId)
        questionStartedAt = SystemClock.elapsedRealtime()
        val favorite = question.uid in repository.data.value.favorites
        _state.value = current.copy(
            currentIndex = index,
            displayOptions = displayOptions,
            selected = emptySet(),
            submitted = false,
            isCorrect = null,
            favorite = favorite,
        )
    }

    private fun buildDisplayOptions(question: Question, sessionId: String): List<QuestionOption> {
        if (!_settings.value.shuffleOptions || question.type == QuestionType.TRUE_FALSE) return question.options
        val seed = (question.uid + "|" + sessionId).hashCode()
        return question.options.shuffled(Random(seed))
    }

    fun toggleOption(optionId: String) {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (current.submitted) return
        if (question.type == QuestionType.MULTIPLE) {
            val newSelected = if (optionId in current.selected) current.selected - optionId else current.selected + optionId
            _state.value = current.copy(selected = newSelected)
        } else {
            _state.value = current.copy(selected = setOf(optionId))
            submitInternal()
        }
    }

    fun submit() {
        val current = _state.value
        if (current.submitted || current.selected.isEmpty()) return
        submitInternal()
    }

    private fun submitInternal() {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (current.submitted) return
        val isCorrect = current.selected == question.answer
        val elapsed = (SystemClock.elapsedRealtime() - questionStartedAt).coerceAtLeast(0L)
        _state.value = current.copy(
            submitted = true,
            isCorrect = isCorrect,
            correctCount = current.correctCount + if (isCorrect) 1 else 0,
            answeredCount = (current.currentIndex + 1).coerceAtMost(current.total),
        )
        val sessionId = current.sessionId
        val uid = question.uid
        val selected = current.selected
        viewModelScope.launch {
            repository.recordAnswer(
                sessionId = sessionId,
                questionUid = uid,
                selected = selected,
                isCorrect = isCorrect,
                elapsedMs = elapsed,
            )
            _events.send(PracticeEvent.Feedback(isCorrect))
            if (_settings.value.autoNext && current.currentIndex < current.questions.lastIndex) {
                autoNextJob?.cancel()
                autoNextJob = viewModelScope.launch {
                    delay(1700)
                    advance()
                }
            }
        }
    }

    fun next() {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        if (!current.submitted) return
        advance()
    }

    private fun advance() {
        val current = _state.value
        if (!current.submitted) return
        if (current.currentIndex >= current.questions.lastIndex) {
            finish()
        } else {
            prepareQuestion(current.currentIndex + 1)
        }
    }

    private fun finish() {
        val id = _state.value.sessionId
        viewModelScope.launch {
            repository.completeSession(id)
            _events.send(PracticeEvent.OpenResult(id))
        }
    }

    fun toggleFavorite() {
        val question = _state.value.currentQuestion ?: return
        val target = !_state.value.favorite
        _state.value = _state.value.copy(favorite = target)
        viewModelScope.launch {
            val actual = repository.toggleFavorite(question.uid)
            if (actual != target) {
                _state.value = _state.value.copy(favorite = actual)
            }
        }
    }

    fun exit() {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        if (current.submitted && current.currentIndex >= current.questions.lastIndex) {
            finish()
            return
        }
        val id = current.sessionId
        viewModelScope.launch {
            repository.closeSession(id)
            _events.send(PracticeEvent.Close)
        }
    }

    override fun onCleared() {
        autoNextJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun factory(
            repository: QuizRepository,
            settingsRepository: SettingsRepository,
            sessionId: String,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                PracticeViewModel(repository, settingsRepository, sessionId)
            }
        }
    }
}
