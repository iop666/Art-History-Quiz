package com.arthistoryquiz.app.domain

import com.arthistoryquiz.app.data.model.PracticeSession

object HistoryPlanner {
    fun visible(sessions: List<PracticeSession>, limit: Int): List<PracticeSession> {
        if (limit == 0) return emptyList()
        val completed = sessions.filter {
            it.status == PracticeSession.STATUS_COMPLETED && it.finishedAt != null
        }.sortedByDescending { it.finishedAt ?: 0L }
        return if (limit < 0) completed else completed.take(limit)
    }
}
