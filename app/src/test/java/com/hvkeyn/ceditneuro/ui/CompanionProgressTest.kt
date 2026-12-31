package com.hvkeyn.ceditneuro.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionProgressTest {
    @Test
    fun levelsUseTheDocumentedCurve() {
        assertEquals(1, CompanionProgress(xp = 0).level())
        assertEquals(2, CompanionProgress(xp = 50).level())
        assertEquals(3, CompanionProgress(xp = 125).level())
        assertEquals(0, CompanionProgress(xp = 50).levelProgress())
        assertEquals(75, CompanionProgress(xp = 50).levelNeed())
    }

    @Test
    fun achievementsFollowCompletedRuns() {
        val first = CompanionProgress(completed = 1)
        assertTrue(CompanionAchievements.earned(first).contains("first_task"))
        val team = CompanionProgress(completed = 10, teamRuns = 1)
        assertTrue(CompanionAchievements.earned(team).contains("ten_tasks"))
        assertTrue(CompanionAchievements.earned(team).contains("team_play"))
        assertTrue(!CompanionAchievements.earned(team).contains("resilient"))
        assertTrue(CompanionAchievements.earned(team.copy(failed = 1)).contains("resilient"))
    }
}
