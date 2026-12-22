package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.GoalWithMilestones
import com.example.data.local.entity.MilestoneEntity
import com.example.data.model.GoalStatus
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface GoalDao {

    @Transaction
    @Query("SELECT * FROM goals ORDER BY status ASC, targetDate ASC, createdAt DESC")
    fun observeAllGoalsWithMilestones(): Flow<List<GoalWithMilestones>>

    @Query("SELECT * FROM goals WHERE id = :goalId LIMIT 1")
    suspend fun getGoalById(goalId: String): GoalEntity?

    @Query("SELECT * FROM milestones WHERE id = :milestoneId LIMIT 1")
    suspend fun getMilestoneById(milestoneId: String): MilestoneEntity?

    @Query("SELECT * FROM milestones WHERE goalId = :goalId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getMilestonesForGoal(goalId: String): List<MilestoneEntity>

    @Query("SELECT * FROM goals ORDER BY createdAt ASC")
    suspend fun getAllGoals(): List<GoalEntity>

    @Query("SELECT * FROM milestones ORDER BY sortOrder ASC")
    suspend fun getAllMilestones(): List<MilestoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity)

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(milestone: MilestoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(milestones: List<MilestoneEntity>)

    @Update
    suspend fun updateMilestone(milestone: MilestoneEntity)

    @Query("DELETE FROM milestones WHERE id = :milestoneId")
    suspend fun deleteMilestoneById(milestoneId: String)

    @Query("DELETE FROM goals WHERE id = :goalId")
    suspend fun deleteGoalById(goalId: String)

    @Query("UPDATE goals SET status = :status, updatedAt = :updatedAt WHERE id = :goalId")
    suspend fun updateGoalStatus(goalId: String, status: GoalStatus, updatedAt: Instant = Instant.now())

    @Query("UPDATE goals SET weeklyReviewNote = :note, updatedAt = :updatedAt WHERE id = :goalId")
    suspend fun updateWeeklyReviewNote(goalId: String, note: String, updatedAt: Instant = Instant.now())

    @Query("UPDATE tasks SET goalId = NULL, updatedAt = :updatedAt WHERE goalId = :goalId")
    suspend fun unlinkTasksForGoal(goalId: String, updatedAt: Instant = Instant.now())

    @Transaction
    suspend fun deleteGoalWithUnlink(goalId: String) {
        unlinkTasksForGoal(goalId)
        deleteGoalById(goalId)
    }

    @Transaction
    suspend fun insertGoalWithMilestones(goal: GoalEntity, milestones: List<MilestoneEntity>) {
        insertGoal(goal)
        if (milestones.isNotEmpty()) {
            insertMilestones(milestones.map { it.copy(goalId = goal.id) })
        }
    }

    @Transaction
    suspend fun toggleMilestoneAndSyncGoalStatus(milestoneId: String) {
        val milestone = getMilestoneById(milestoneId) ?: return
        val now = Instant.now()
        val nowDone = !milestone.isCompleted
        updateMilestone(
            milestone.copy(
                isCompleted = nowDone,
                completedAt = if (nowDone) now else null
            )
        )
        val goal = getGoalById(milestone.goalId) ?: return
        val all = getMilestonesForGoal(goal.id)
        val allCompleted = all.isNotEmpty() && all.all { it.isCompleted }
        val nextStatus = when {
            allCompleted && goal.status == GoalStatus.ACTIVE -> GoalStatus.COMPLETED
            !allCompleted && goal.status == GoalStatus.COMPLETED -> GoalStatus.ACTIVE
            else -> goal.status
        }
        if (nextStatus != goal.status) {
            updateGoal(goal.copy(status = nextStatus, updatedAt = now))
        }
    }
}
