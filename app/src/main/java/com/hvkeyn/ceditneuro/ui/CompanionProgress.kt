package com.hvkeyn.ceditneuro.ui

import android.content.Context
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/** Local growth record for the pet. It stores progress, never a model rating. */
@Serializable
data class CompanionProgress(
    val xp: Int = 0,
    val completed: Int = 0,
    val failed: Int = 0,
    val teamRuns: Int = 0,
    val workMs: Long = 0L,
    val achievements: List<String> = emptyList(),
    val lastDay: String = "",
    val dayCompleted: Int = 0,
    val dayFailed: Int = 0,
    val dayWorkMs: Long = 0L,
    /** Unix millis until which the pet stays quiet. 0 means not in DND. */
    val dndUntil: Long = 0L,
) {
    /** Level 1 starts at 0 XP and each level needs 50 + 25 * (level - 1). */
    fun level(): Int {
        var level = 1
        var left = xp.coerceAtLeast(0)
        var need = 50
        while (left >= need) {
            left -= need
            level++
            need += 25
        }
        return level
    }

    fun levelProgress(): Int {
        var left = xp.coerceAtLeast(0)
        var need = 50
        while (left >= need) {
            left -= need
            need += 25
        }
        return left.coerceIn(0, need)
    }

    fun levelNeed(): Int {
        var level = 1
        var need = 50
        while (level < level()) {
            level++
            need += 25
        }
        return need
    }

    fun dnd(now: Long): Boolean = dndUntil > now
}

data class CompanionAchievement(
    val id: String,
    val title: String,
    val description: String,
    val earned: (CompanionProgress) -> Boolean,
)

object CompanionAchievements {
    val all: List<CompanionAchievement> = listOf(
        CompanionAchievement("first_task", "First light", "Finish one agent run.") { it.completed >= 1 },
        CompanionAchievement("ten_tasks", "Ten steps", "Finish ten agent runs.") { it.completed >= 10 },
        CompanionAchievement("fifty_tasks", "The long road", "Finish fifty agent runs.") { it.completed >= 50 },
        CompanionAchievement("team_play", "Good company", "Finish a run with helpers.") { it.teamRuns >= 1 },
        CompanionAchievement("level_five", "Growing up", "Reach level 5.") { it.level() >= 5 },
        CompanionAchievement("resilient", "Try again", "Finish after a failed run.") { it.completed > 0 && it.failed > 0 },
    )

    fun earned(progress: CompanionProgress): List<String> =
        all.filter { it.earned(progress) }.map { it.id }
}

/**
 * A small persisted pet record. It lives in the app's private files, so a profile
 * backup never carries an agent's API key with it. Changes are broadcast to the
 * companion component; no background service is required.
 */
object CompanionProgressStore {
    private const val FILE = "companion-progress.json"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
    private val _changes = MutableSharedFlow<CompanionProgress>(replay = 1, extraBufferCapacity = 4)
    val changes = _changes.asSharedFlow()

    @Synchronized
    fun peek(context: Context): CompanionProgress = read(context)

    @Synchronized
    fun update(context: Context, transform: (CompanionProgress) -> CompanionProgress): CompanionProgress {
        val before = read(context)
        val after = transform(before).copy(achievements = emptyList())
        val withAchievements = after.copy(achievements = CompanionAchievements.earned(after))
        write(context, withAchievements)
        _changes.tryEmit(withAchievements)
        return withAchievements
    }

    /** Record one finished agent run: task growth, optional helper work, and a new day. */
    fun recordRun(
        context: Context,
        success: Boolean,
        durationMs: Long,
        usedTeam: Boolean,
    ): CompanionProgress {
        val today = LocalDate.now().toString()
        return update(context) { old ->
            val freshDay = if (old.lastDay != today) old.copy(
                lastDay = today, dayCompleted = 0, dayFailed = 0, dayWorkMs = 0L,
            ) else old
            val gained = if (success) 12 + (durationMs / 60_000L).coerceIn(0L, 8L).toInt() + (if (usedTeam) 2 else 0) else 3
            freshDay.copy(
                xp = freshDay.xp + gained,
                completed = freshDay.completed + if (success) 1 else 0,
                failed = freshDay.failed + if (success) 0 else 1,
                teamRuns = freshDay.teamRuns + if (usedTeam) 1 else 0,
                workMs = freshDay.workMs + durationMs.coerceAtLeast(0L),
                dayCompleted = freshDay.dayCompleted + if (success) 1 else 0,
                dayFailed = freshDay.dayFailed + if (success) 0 else 1,
                dayWorkMs = freshDay.dayWorkMs + durationMs.coerceAtLeast(0L),
            )
        }
    }

    fun setDnd(context: Context, until: Long): CompanionProgress =
        update(context) { it.copy(dndUntil = until) }

    private fun read(context: Context): CompanionProgress {
        val file = File(context.filesDir, FILE)
        if (!file.isFile) return CompanionProgress(lastDay = LocalDate.now().toString())
        return runCatching { json.decodeFromString<CompanionProgress>(file.readText()) }
            .getOrElse { CompanionProgress(lastDay = LocalDate.now().toString()) }
    }

    private fun write(context: Context, progress: CompanionProgress) {
        val file = File(context.filesDir, FILE)
        val tmp = File(context.filesDir, "$FILE.tmp")
        tmp.writeText(json.encodeToString(progress), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
            tmp.delete()
        }
    }
}
