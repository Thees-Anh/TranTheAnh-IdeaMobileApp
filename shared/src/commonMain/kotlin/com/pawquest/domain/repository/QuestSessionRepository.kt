package com.pawquest.domain.repository

import com.pawquest.domain.model.QuestCompletions
import com.pawquest.domain.model.StartedQuestSession

/** Narrow UI bridge to existing server session operations; never calculates grants. */
interface QuestSessionRepository {
    suspend fun start(questId: String): StartedQuestSession
    suspend fun dailyRewardCount(): Int
    /**
     * Quests the user has finished: daily quests on [today] (UTC reward day, like the habit calendar),
     * one-time quests on any day. Read-only; it never grants anything.
     */
    suspend fun completedQuests(dailyIds: Collection<String>, oneTimeIds: Collection<String>,
        today: kotlinx.datetime.LocalDate): QuestCompletions = QuestCompletions()
}
