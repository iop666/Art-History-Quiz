package com.arthistoryquiz.app.ui.practice

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.arthistoryquiz.app.data.QuizRepository
import com.arthistoryquiz.app.data.SettingsRepository
import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.ItemStatus
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.Question
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.QuestionOption
import com.arthistoryquiz.app.data.model.QuestionType
import com.arthistoryquiz.app.data.model.SessionItem
import com.arthistoryquiz.app.data.model.UserSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class PracticeUiState(
    val loading: Boolean = true,
    val missing: Boolean = false,
    val sessionId: String = "",
    val sessionTitle: String = "",
    val sessionSubtitle: String = "",
    val mode: String = "",
    val answerMode: AnswerMode = AnswerMode.IMMEDIATE,
    val timerSeconds: Int = 0,
    val totalTimeMinutes: Int = 0,
    val endless: Boolean = false,
    val questions: List<Question> = emptyList(),
    val currentIndex: Int = 0,
    val displayOptions: List<QuestionOption> = emptyList(),
    val selected: Set<String> = emptySet(),
    val submitted: Boolean = false,
    val isCorrect: Boolean? = null,
    val favorite: Boolean = false,
    val correctCount: Int = 0,
    val doneCount: Int = 0,
    val itemStates: Map<Int, SessionItem> = emptyMap(),
    val remainingSeconds: Int? = null,
    val timerExpired: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val sessionElapsedSeconds: Long = 0L,
    val examRemainingSeconds: Int? = null,
    val examElapsedSeconds: Long = 0L,
    val examTimeExpired: Boolean = false,
    val autoNextOnSelect: Boolean = false,
    val displayMode: QuestionDisplayMode = QuestionDisplayMode.ONE_PER_PAGE,
    val fontScale: Float = 1f,
    val displayOptionsByIndex: Map<Int, List<QuestionOption>> = emptyMap(),
) {
    val currentQuestion: Question? get() = questions.getOrNull(currentIndex)
    val total: Int get() = questions.size
    val isLastQuestion: Boolean get() = currentIndex >= questions.lastIndex
    val progress: Float
        get() = when {
            answerMode == AnswerMode.RECITE && total > 0 -> (currentIndex + 1).toFloat() / total
            total == 0 -> 0f
            else -> doneCount.toFloat() / total.toFloat()
        }
    val canSubmit: Boolean get() = selected.isNotEmpty() && !submitted
    val optionsLocked: Boolean get() = examTimeExpired && !submitted
    val currentIsObjective: Boolean get() = currentQuestion?.type?.isObjective == true
    val currentIsSubjective: Boolean get() = currentQuestion?.type?.isObjective == false
    val canRevealSubjectiveAnswer: Boolean
        get() = answerMode == AnswerMode.IMMEDIATE &&
            currentIsSubjective &&
            !submitted &&
            !currentSkipped &&
            !optionsLocked
    val revealAnswer: Boolean
        get() = answerMode == AnswerMode.RECITE || (answerMode == AnswerMode.IMMEDIATE && submitted)
    val showCaption: Boolean get() = revealAnswer
    val currentItem: SessionItem? get() = itemStates[currentIndex]
    val currentSkipped: Boolean get() = currentItem?.status == ItemStatus.SKIPPED
    val canSkip: Boolean get() = timerExpired && answerMode != AnswerMode.RECITE && !revealAnswer && !currentSkipped && selected.isEmpty()
    val timerRunning: Boolean get() = remainingSeconds != null && !timerExpired && !revealAnswer
    val examTimeRunning: Boolean get() = examRemainingSeconds != null && !examTimeExpired && !revealAnswer
}

data class PracticeClockState(
    val remainingSeconds: Int? = null,
    val timerExpired: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val sessionElapsedSeconds: Long = 0L,
    val examRemainingSeconds: Int? = null,
    val examElapsedSeconds: Long = 0L,
    val examTimeExpired: Boolean = false,
)

internal fun PracticeUiState.revealSubjectiveAnswerState(
    elapsedMs: Long,
    now: Long,
): PracticeUiState {
    val question = currentQuestion ?: return this
    if (!canRevealSubjectiveAnswer) return this
    val safeElapsed = elapsedMs.coerceIn(0L, 3_600_000L)
    val item = SessionItem(
        sessionId = sessionId,
        index = currentIndex,
        questionUid = question.uid,
        selected = emptySet(),
        status = ItemStatus.ANSWERED,
        isCorrect = null,
        elapsedMs = safeElapsed,
        updatedAt = now,
        appeared = true,
    )
    val newItems = itemStates + (currentIndex to item)
    return copy(
        submitted = true,
        isCorrect = null,
        itemStates = newItems,
        doneCount = newItems.values.count { it.status == ItemStatus.ANSWERED },
        remainingSeconds = null,
        timerExpired = false,
        elapsedSeconds = (safeElapsed / 1000L).coerceAtLeast(elapsedSeconds),
    )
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

    private val _clock = MutableStateFlow(PracticeClockState())
    val clock: StateFlow<PracticeClockState> = _clock.asStateFlow()

    private val _events = Channel<PracticeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val _settings = MutableStateFlow(UserSettings())
    private var questionStartedAt: Long = SystemClock.elapsedRealtime()
    private var autoNextJob: Job? = null
    private var timerJob: Job? = null
    private var examTimerJob: Job? = null
    private var sessionTimerJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _settings.value = settings
                _state.update { it.copy(fontScale = settings.practiceFontScale) }
            }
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
        val questions = session.questionUids.mapNotNull(data::questionByUid)
        if (questions.isEmpty() || questions.size != session.questionUids.size) {
            _state.value = _state.value.copy(loading = false, missing = true, sessionTitle = session.title)
            return
        }
        if (session.status == PracticeSession.STATUS_COMPLETED) {
            viewModelScope.launch {
                if (session.answerMode == AnswerMode.RECITE) _events.send(PracticeEvent.Close)
                else _events.send(PracticeEvent.OpenResult(session.id))
            }
            return
        }
        val storedItems = data.itemsOfSession(sessionId)
        val items: Map<Int, SessionItem> = if (storedItems.isNotEmpty()) {
            storedItems.associateBy { it.index }
        } else {
            // Sessions created before per-item persistence existed fall back to attempts.
            val latestAttemptByUid = data.attempts.filter { it.sessionId == sessionId }
                .groupBy { it.questionUid }
                .mapValues { (_, list) -> list.last() }
            questions.mapIndexedNotNull { index, q ->
                latestAttemptByUid[q.uid]?.let { a ->
                    index to SessionItem(
                        sessionId = sessionId,
                        index = index,
                        questionUid = q.uid,
                        selected = a.selected,
                        status = ItemStatus.ANSWERED,
                        isCorrect = a.isCorrect,
                        elapsedMs = a.elapsedMs,
                        updatedAt = a.answeredAt,
                        appeared = true,
                    )
                }
            }.toMap()
        }
        val safeIndex = session.currentIndex.coerceIn(0, questions.lastIndex)
        _state.value = PracticeUiState(
            loading = false,
            sessionId = session.id,
            sessionTitle = session.title,
            sessionSubtitle = session.subtitle,
            mode = session.mode,
            answerMode = session.answerMode,
            timerSeconds = session.timerSeconds,
            totalTimeMinutes = session.totalTimeMinutes,
            sessionElapsedSeconds = ((System.currentTimeMillis() - session.startedAt).coerceAtLeast(0L) / 1000L),
            endless = session.endless,
            autoNextOnSelect = session.autoNextOnSelect,
            displayMode = session.displayMode,
            questions = questions,
            itemStates = items,
            fontScale = _settings.value.practiceFontScale,
            displayOptionsByIndex = questions.mapIndexed { index, question ->
                index to buildDisplayOptions(question, sessionId)
            }.toMap(),
        )
        _clock.value = PracticeClockState(sessionElapsedSeconds = _state.value.sessionElapsedSeconds)
        startSessionTimer()
        startExamTimerIfNeeded(session.totalTimeMinutes)
        prepareQuestion(safeIndex, persistIndex = false, initialLoad = true)
    }

    private fun startSessionTimer() {
        sessionTimerJob?.cancel()
        sessionTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _clock.update { it.copy(sessionElapsedSeconds = it.sessionElapsedSeconds + 1L) }
            }
        }
    }

    private fun startExamTimerIfNeeded(totalMinutes: Int) {
        examTimerJob?.cancel()
        examTimerJob = null
        if (totalMinutes <= 0) {
            _state.update { it.copy(examRemainingSeconds = null, examElapsedSeconds = 0L, examTimeExpired = false) }
            _clock.update { it.copy(examRemainingSeconds = null, examElapsedSeconds = 0L, examTimeExpired = false) }
            return
        }
        val totalSeconds = totalMinutes.coerceIn(1, 600) * 60
        _state.update { it.copy(examRemainingSeconds = totalSeconds, examElapsedSeconds = 0L, examTimeExpired = false) }
        _clock.update { it.copy(examRemainingSeconds = totalSeconds, examElapsedSeconds = 0L, examTimeExpired = false) }
        examTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000)
                remaining--
                val elapsed = _clock.value.examElapsedSeconds + 1L
                _clock.update { it.copy(examRemainingSeconds = remaining, examElapsedSeconds = elapsed) }
            }
            _clock.update { it.copy(examTimeExpired = true) }
            _state.update { it.copy(examTimeExpired = true) }
            expireExam()
        }
    }

    private fun doneCountFor(items: Map<Int, SessionItem>, mode: AnswerMode): Int = when (mode) {
        AnswerMode.IMMEDIATE -> items.values.count { it.status == ItemStatus.ANSWERED }
        AnswerMode.DEFERRED -> items.values.count {
            it.status == ItemStatus.ANSWERED || (it.status == ItemStatus.DRAFT && it.selected.isNotEmpty())
        }
        AnswerMode.RECITE -> items.values.count { it.isProcessed }
    }

    private fun prepareQuestion(index: Int, persistIndex: Boolean = true, initialLoad: Boolean = false) {
        autoNextJob?.cancel()
        cancelTimer()
        val current = _state.value
        val question = current.questions.getOrNull(index) ?: return
        val displayOptions = buildDisplayOptions(question, current.sessionId)
        val item = current.itemStates[index]
        val mode = current.answerMode
        val selected = when (mode) {
            AnswerMode.RECITE -> if (question.type == QuestionType.FILL_BLANK) {
                setOf(question.referenceAnswer)
            } else {
                question.answer
            }
            AnswerMode.DEFERRED -> item?.selected ?: emptySet()
            AnswerMode.IMMEDIATE -> if (item?.status == ItemStatus.ANSWERED) item.selected else emptySet()
        }
        val revealed = mode == AnswerMode.RECITE || (mode == AnswerMode.IMMEDIATE && item?.status == ItemStatus.ANSWERED)
        val correct = if (mode == AnswerMode.IMMEDIATE && item?.status == ItemStatus.ANSWERED) item.isCorrect else null
        val shouldRecordAppearance = mode != AnswerMode.RECITE &&
            !revealed &&
            item?.appeared != true &&
            item?.status != ItemStatus.ANSWERED &&
            item?.status != ItemStatus.SKIPPED
        questionStartedAt = SystemClock.elapsedRealtime()
        val items = if (shouldRecordAppearance) {
            val appearedItem = (item ?: SessionItem(
                sessionId = sessionId,
                index = index,
                questionUid = question.uid,
                status = ItemStatus.UNSEEN,
            )).copy(appeared = true)
            current.itemStates + (index to appearedItem)
        } else {
            current.itemStates
        }
        _state.value = current.copy(
            currentIndex = index,
            displayOptions = displayOptions,
            selected = selected,
            submitted = revealed,
            isCorrect = correct,
            favorite = question.uid in repository.data.value.favorites,
            itemStates = items,
            correctCount = items.values.count { it.status == ItemStatus.ANSWERED && it.isCorrect == true },
            doneCount = doneCountFor(items, mode),
            remainingSeconds = null,
            timerExpired = false,
            elapsedSeconds = 0L,
        )
        _clock.update {
            it.copy(
                remainingSeconds = null,
                timerExpired = false,
                elapsedSeconds = 0L,
            )
        }
        if (persistIndex) {
            viewModelScope.launch { repository.updateSessionIndex(sessionId, index) }
        }
        if (shouldRecordAppearance) {
            viewModelScope.launch { repository.recordQuestionAppearance(sessionId, index, question.uid) }
        }
        if (mode != AnswerMode.RECITE && !revealed && item?.status != ItemStatus.ANSWERED && item?.status != ItemStatus.SKIPPED) {
            startTimer()
        }
    }

    private fun buildDisplayOptions(question: Question, sessionId: String): List<QuestionOption> {
        if (!_settings.value.shuffleOptions || question.type == QuestionType.TRUE_FALSE) return question.options
        val seed = (question.uid + "|" + sessionId).hashCode()
        return question.options.shuffled(Random(seed))
    }

    private fun startTimer() {
        cancelTimer()
        val seconds = _state.value.timerSeconds
        _state.update { it.copy(remainingSeconds = seconds.takeIf { it > 0 }, timerExpired = false) }
        _clock.update {
            it.copy(
                remainingSeconds = seconds.takeIf { it > 0 },
                timerExpired = false,
                elapsedSeconds = 0L,
            )
        }
        if (seconds <= 0) return
        timerJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                delay(1000)
                val elapsed = _clock.value.elapsedSeconds + 1L
                remaining--
                _clock.update { it.copy(remainingSeconds = remaining, elapsedSeconds = elapsed) }
                if (remaining == 0) {
                    _clock.update { it.copy(timerExpired = true, elapsedSeconds = seconds.toLong()) }
                    _state.update { it.copy(timerExpired = true, elapsedSeconds = seconds.toLong()) }
                }
            }
        }
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun toggleOption(optionId: String) {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (question.type == QuestionType.FILL_BLANK) return
        if (current.answerMode == AnswerMode.RECITE) return
        if (current.optionsLocked) return
        if (current.answerMode == AnswerMode.IMMEDIATE) {
            if (current.submitted) return
            if (question.type == QuestionType.MULTIPLE) {
                val newSelected = if (optionId in current.selected) current.selected - optionId else current.selected + optionId
                _state.value = current.copy(selected = newSelected)
            } else {
                _state.value = current.copy(selected = setOf(optionId))
            }
            return
        }
        // DEFERRED: record the draft without revealing correctness.
        val newSelected = if (question.type == QuestionType.MULTIPLE) {
            if (optionId in current.selected) current.selected - optionId else current.selected + optionId
        } else {
            setOf(optionId)
        }
        _state.value = current.copy(selected = newSelected)
        persistDraft(current.currentIndex, question.uid, newSelected)
        if (current.autoNextOnSelect && question.type in setOf(QuestionType.SINGLE, QuestionType.TRUE_FALSE) && newSelected.isNotEmpty()) {
            scheduleAutoAdvance(200L)
        }
    }

    fun toggleOptionAt(index: Int, optionId: String) {
        val current = _state.value
        if (current.answerMode != AnswerMode.DEFERRED || current.examTimeExpired) return
        val question = current.questions.getOrNull(index) ?: return
        if (question.type == QuestionType.FILL_BLANK) return
        val previous = current.itemStates[index]
        val previousSelected = previous?.selected ?: emptySet()
        val newSelected = if (question.type == QuestionType.MULTIPLE) {
            if (optionId in previousSelected) previousSelected - optionId else previousSelected + optionId
        } else {
            setOf(optionId)
        }
        persistDraftAt(index, question.uid, newSelected)
    }

    fun setFillAnswerAt(index: Int, value: String) {
        val current = _state.value
        if (current.answerMode != AnswerMode.DEFERRED || current.examTimeExpired) return
        val question = current.questions.getOrNull(index) ?: return
        if (question.type != QuestionType.FILL_BLANK) return
        val cleaned = value.take(120)
        persistDraftAt(index, question.uid, if (cleaned.isBlank()) emptySet() else setOf(cleaned))
    }

    fun markQuestionsAppeared(indices: List<Int>) {
        val current = _state.value
        if (current.answerMode != AnswerMode.DEFERRED) return
        val newItems = current.itemStates.toMutableMap()
        val toRecord = mutableListOf<Pair<Int, Question>>()
        indices.forEach { index ->
            val question = current.questions.getOrNull(index) ?: return@forEach
            val existing = newItems[index]
            if (
                existing?.appeared == true ||
                existing?.status == ItemStatus.ANSWERED ||
                existing?.status == ItemStatus.SKIPPED
            ) return@forEach
            newItems[index] = (existing ?: SessionItem(
                sessionId = sessionId,
                index = index,
                questionUid = question.uid,
                status = ItemStatus.UNSEEN,
            )).copy(appeared = true)
            toRecord += index to question
        }
        if (toRecord.isEmpty()) return
        _state.value = current.copy(itemStates = newItems)
        toRecord.forEach { (index, question) ->
            viewModelScope.launch { repository.recordQuestionAppearance(sessionId, index, question.uid) }
        }
    }

    fun setFillAnswer(value: String) {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (question.type != QuestionType.FILL_BLANK) return
        if (current.answerMode == AnswerMode.RECITE || current.revealAnswer || current.optionsLocked) return
        val cleaned = value.take(120)
        val newSelected = if (cleaned.isBlank()) emptySet() else setOf(cleaned)
        _state.value = current.copy(selected = newSelected)
        if (current.answerMode == AnswerMode.DEFERRED) {
            persistDraft(current.currentIndex, question.uid, newSelected)
        }
    }

    private fun persistDraft(index: Int, questionUid: String, selected: Set<String>) {
        val current = _state.value
        val previous = current.itemStates[index]
        val newItems = current.itemStates.toMutableMap()
        if (selected.isEmpty()) {
            if (previous != null) {
                newItems[index] = previous.copy(
                    selected = emptySet(),
                    status = ItemStatus.UNSEEN,
                    isCorrect = null,
                    updatedAt = System.currentTimeMillis(),
                    appeared = true,
                )
            }
        } else {
            newItems[index] = SessionItem(
                sessionId = sessionId,
                index = index,
                questionUid = questionUid,
                selected = selected,
                status = ItemStatus.DRAFT,
                isCorrect = null,
                elapsedMs = previous?.elapsedMs ?: 0L,
                updatedAt = System.currentTimeMillis(),
                appeared = true,
            )
        }
        _state.value = current.copy(
            itemStates = newItems,
            doneCount = doneCountFor(newItems, current.answerMode),
        )
        viewModelScope.launch { repository.saveSessionDraft(sessionId, index, questionUid, selected) }
    }

    private fun persistDraftAt(index: Int, questionUid: String, selected: Set<String>) {
        val current = _state.value
        val previous = current.itemStates[index]
        val newItems = current.itemStates.toMutableMap()
        newItems[index] = SessionItem(
            sessionId = sessionId,
            index = index,
            questionUid = questionUid,
            selected = selected,
            status = if (selected.isEmpty()) ItemStatus.UNSEEN else ItemStatus.DRAFT,
            isCorrect = null,
            elapsedMs = previous?.elapsedMs ?: 0L,
            updatedAt = System.currentTimeMillis(),
            appeared = true,
        )
        _state.value = current.copy(
            selected = if (index == current.currentIndex) selected else current.selected,
            itemStates = newItems,
            doneCount = doneCountFor(newItems, current.answerMode),
        )
        viewModelScope.launch { repository.saveSessionDraft(sessionId, index, questionUid, selected) }
    }

    fun submit() {
        val current = _state.value
        if (current.answerMode == AnswerMode.IMMEDIATE && !current.submitted && current.selected.isNotEmpty()) {
            submitImmediate()
        } else if (current.answerMode == AnswerMode.DEFERRED && current.timerExpired && current.selected.isNotEmpty()) {
            cancelTimer()
            advance()
        }
    }

    fun revealSubjectiveAnswer() {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (!current.canRevealSubjectiveAnswer) return
        cancelTimer()
        val elapsed = (SystemClock.elapsedRealtime() - questionStartedAt).coerceAtLeast(0L)
        _state.value = current.revealSubjectiveAnswerState(elapsed, System.currentTimeMillis())
        _clock.update {
            it.copy(
                remainingSeconds = null,
                timerExpired = false,
                elapsedSeconds = (elapsed / 1000L).coerceAtLeast(it.elapsedSeconds),
            )
        }
        val index = current.currentIndex
        viewModelScope.launch {
            repository.recordSubjectiveReview(
                sessionId = sessionId,
                questionUid = question.uid,
                elapsedMs = elapsed,
                answerIndex = index,
            )
        }
    }

    private fun submitImmediate(finishAfter: Boolean = false) {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (current.submitted || current.selected.isEmpty()) return
        cancelTimer()
        val isCorrect = question.isSelectionCorrect(current.selected)
        val elapsed = (SystemClock.elapsedRealtime() - questionStartedAt).coerceAtLeast(0L)
        val item = SessionItem(
            sessionId = sessionId,
            index = current.currentIndex,
            questionUid = question.uid,
            selected = current.selected,
            status = ItemStatus.ANSWERED,
            isCorrect = isCorrect,
            elapsedMs = elapsed,
            updatedAt = System.currentTimeMillis(),
            appeared = true,
        )
        val newItems = current.itemStates + (current.currentIndex to item)
        val elapsedSeconds = (elapsed / 1000L).coerceAtLeast(_clock.value.elapsedSeconds)
        _state.value = current.copy(
            submitted = true,
            isCorrect = isCorrect,
            itemStates = newItems,
            correctCount = newItems.values.count { it.status == ItemStatus.ANSWERED && it.isCorrect == true },
            doneCount = doneCountFor(newItems, current.answerMode),
            remainingSeconds = null,
            timerExpired = false,
            elapsedSeconds = elapsedSeconds,
        )
        _clock.update {
            it.copy(
                remainingSeconds = null,
                timerExpired = false,
                elapsedSeconds = elapsedSeconds,
            )
        }
        val index = current.currentIndex
        val selected = current.selected
        viewModelScope.launch {
            repository.recordAnswer(
                sessionId = sessionId,
                questionUid = question.uid,
                selected = selected,
                isCorrect = isCorrect,
                elapsedMs = elapsed,
                answerIndex = index,
            )
            _events.send(PracticeEvent.Feedback(isCorrect))
            if (finishAfter) {
                finishImmediate()
                return@launch
            }
            if (_state.value.autoNextOnSelect && isCorrect && !_state.value.endless && index < _state.value.questions.lastIndex) {
                scheduleAutoAdvance(200L)
            }
        }
    }

    private fun expireExam() {
        autoNextJob?.cancel()
        cancelTimer()
        val current = _state.value
        if (current.loading || current.missing) return
        if (current.answerMode == AnswerMode.RECITE) {
            finishRecite()
            return
        }
        if (current.answerMode == AnswerMode.IMMEDIATE && current.selected.isNotEmpty() && !current.submitted) {
            submitImmediate(finishAfter = true)
        } else {
            when (current.answerMode) {
                AnswerMode.IMMEDIATE -> finishImmediate()
                AnswerMode.DEFERRED -> finishDeferred()
                AnswerMode.RECITE -> finishRecite()
            }
        }
    }

    private fun scheduleAutoAdvance(delayMillis: Long) {
        autoNextJob?.cancel()
        autoNextJob = viewModelScope.launch {
            delay(delayMillis)
            advance()
        }
    }

    fun next() {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        if (current.answerMode == AnswerMode.RECITE) {
            advance()
            return
        }
        if (current.answerMode == AnswerMode.IMMEDIATE && current.submitted) {
            advance()
            return
        }
        if (current.selected.isEmpty()) {
            markSkippedAndAdvance()
            return
        }
        if (current.answerMode == AnswerMode.IMMEDIATE && !current.submitted) {
            submitImmediate()
            return
        }
        advance()
    }

    fun previous() {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        if (current.currentIndex > 0) {
            prepareQuestion(current.currentIndex - 1)
        }
    }

    fun jumpTo(index: Int) {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        if (index in current.questions.indices) {
            prepareQuestion(index)
        }
    }

    fun skipCurrent() {
        autoNextJob?.cancel()
        autoNextJob = null
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (current.answerMode == AnswerMode.RECITE) return
        if (current.answerMode == AnswerMode.IMMEDIATE && current.submitted) return
        markSkippedAndAdvance()
    }

    private fun markSkippedAndAdvance() {
        val current = _state.value
        val question = current.currentQuestion ?: return
        if (current.answerMode == AnswerMode.RECITE) return
        if (current.submitted || current.selected.isNotEmpty()) return
        cancelTimer()
        val index = current.currentIndex
        val item = SessionItem(
            sessionId = sessionId,
            index = index,
            questionUid = question.uid,
            selected = emptySet(),
            status = ItemStatus.SKIPPED,
            isCorrect = null,
            elapsedMs = (SystemClock.elapsedRealtime() - questionStartedAt).coerceAtLeast(0L),
            updatedAt = System.currentTimeMillis(),
            appeared = true,
        )
        val newItems = current.itemStates + (index to item)
        _state.value = current.copy(
            selected = emptySet(),
            submitted = false,
            isCorrect = null,
            itemStates = newItems,
            doneCount = doneCountFor(newItems, current.answerMode),
            remainingSeconds = null,
            timerExpired = false,
        )
        _clock.update { it.copy(remainingSeconds = null, timerExpired = false) }
        viewModelScope.launch {
            repository.skipSessionQuestion(sessionId, index, question.uid)
            advanceInternal()
        }
    }

    private fun advance() {
        viewModelScope.launch { advanceInternal() }
    }

    private suspend fun advanceInternal() {
        val current = _state.value
        val index = current.currentIndex
        if (index < current.questions.lastIndex) {
            prepareQuestion(index + 1)
            return
        }
        if (current.endless) {
            if (repository.appendEndlessQuestions(sessionId)) {
                val updatedSession = repository.data.value.sessions.firstOrNull { it.id == sessionId }
                if (updatedSession != null) {
                    val questions = updatedSession.questionUids.mapNotNull { uid ->
                        repository.data.value.questionByUid(uid)
                    }
                    if (questions.size > current.questions.size) {
                        _state.update { it.copy(questions = questions) }
                        prepareQuestion(index + 1)
                        return
                    }
                }
            }
        }
        when (current.answerMode) {
            AnswerMode.IMMEDIATE -> finishImmediate()
            AnswerMode.DEFERRED -> finishDeferred()
            AnswerMode.RECITE -> finishRecite()
        }
    }

    private fun finishImmediate() {
        examTimerJob?.cancel()
        examTimerJob = null
        sessionTimerJob?.cancel()
        sessionTimerJob = null
        viewModelScope.launch {
            repository.completeSession(sessionId)
            _events.send(PracticeEvent.OpenResult(sessionId))
        }
    }

    private fun finishDeferred() {
        examTimerJob?.cancel()
        examTimerJob = null
        sessionTimerJob?.cancel()
        sessionTimerJob = null
        viewModelScope.launch {
            repository.completeDeferredSession(sessionId)
            _events.send(PracticeEvent.OpenResult(sessionId))
        }
    }

    private fun finishRecite() {
        examTimerJob?.cancel()
        examTimerJob = null
        sessionTimerJob?.cancel()
        sessionTimerJob = null
        viewModelScope.launch {
            repository.completeSession(sessionId)
            _events.send(PracticeEvent.Close)
        }
    }

    /** Used by the overview sheet to submit / end the session immediately. */
    fun finishSessionNow() {
        autoNextJob?.cancel()
        cancelTimer()
        examTimerJob?.cancel()
        examTimerJob = null
        sessionTimerJob?.cancel()
        sessionTimerJob = null
        val current = _state.value
        when (current.answerMode) {
            AnswerMode.IMMEDIATE -> finishImmediate()
            AnswerMode.DEFERRED -> finishDeferred()
            AnswerMode.RECITE -> finishRecite()
        }
    }

    fun toggleFavorite() {
        val question = _state.value.currentQuestion ?: return
        val target = !_state.value.favorite
        _state.update { it.copy(favorite = target) }
        viewModelScope.launch {
            val actual = repository.toggleFavorite(question.uid)
            if (actual != target) _state.update { it.copy(favorite = actual) }
        }
    }

    fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.4f)
        _state.update { it.copy(fontScale = clamped) }
        viewModelScope.launch { settingsRepository.setPracticeFontScale(clamped) }
    }

    fun exit() {
        autoNextJob?.cancel()
        autoNextJob = null
        cancelTimer()
        examTimerJob?.cancel()
        examTimerJob = null
        sessionTimerJob?.cancel()
        sessionTimerJob = null
        val current = _state.value
        if (current.answerMode == AnswerMode.IMMEDIATE && current.submitted && current.isLastQuestion) {
            finishImmediate()
            return
        }
        viewModelScope.launch {
            repository.closeSession(sessionId)
            _events.send(PracticeEvent.Close)
        }
    }

    override fun onCleared() {
        autoNextJob?.cancel()
        timerJob?.cancel()
        examTimerJob?.cancel()
        sessionTimerJob?.cancel()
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
