package com.pawquest.domain.model

import kotlin.time.Instant

/** [done]: finished (daily: today, one-time: ever). [doneToday]: finished on today's UTC reward day. */
data class QuestCompletions(val done: Set<String> = emptySet(), val doneToday: Set<String> = emptySet())

data class StartedQuestSession(val id: String, val questId: String, val endsAt: Instant)
