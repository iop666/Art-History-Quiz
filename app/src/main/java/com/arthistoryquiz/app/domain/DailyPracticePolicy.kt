package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.AnswerMode
import com.arthistoryquiz.app.data.model.PracticeOptions
import com.arthistoryquiz.app.data.model.PracticeScope
import com.arthistoryquiz.app.data.model.PracticeSession
import com.arthistoryquiz.app.data.model.QuestionDisplayMode
import com.arthistoryquiz.app.data.model.ScopeKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object DailyPracticePolicy {
    fun scope(): PracticeScope = PracticeScope(
        kind = ScopeKind.DAILY,
        title = "日常刷题",
        subtitle = "全部书目 · 仅单选题 · 随机抽取",
    )

    fun options(): PracticeOptions = PracticeOptions(
        answerMode = AnswerMode.IMMEDIATE,
        timerSeconds = 0,
        endless = false,
        autoNextOnSelect = false,
        totalTimeMinutes = 0,
        prioritizeUnseen = true,
        boostWrongQuestions = true,
        displayMode = QuestionDisplayMode.ONE_PER_PAGE,
    )

    fun isCompletedToday(
        sessions: List<PracticeSession>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Boolean = sessions.any { session ->
        session.status == PracticeSession.STATUS_COMPLETED &&
            session.finishedAt != null &&
            (session.mode.equals("DAILY", ignoreCase = true) || session.title == "日常刷题") &&
            Instant.ofEpochMilli(session.finishedAt).atZone(zoneId).toLocalDate() == today
    }
}
