package com.taskforge.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String = "bolt",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val enabled: Boolean = true,
    val triggerType: String,
    val triggerConfigJson: String = "{}",
    val constraintsJson: String = "[]",
    val constraintMode: String = "ALL",
    val entryTaskId: String,
    val exitTaskId: String? = null,
    val cooldownSeconds: Int = 0,
    val priority: Int = 5,
    val lastTriggeredAt: Long = 0L,
    val isCurrentlyActive: Boolean = false
)

@Serializable
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val actionsJson: String = "[]",
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "variables")
data class VariableEntity(
    @PrimaryKey val name: String,
    val value: String,
    val projectId: String = "default",
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "run_logs")
data class RunLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val sourceType: String,
    val sourceName: String,
    val status: String,
    val message: String,
    val durationMs: Long = 0L
)

@Serializable
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val projectId: String = "default",
    val title: String,
    val description: String = "",
    val category: String = "Produktif",
    val targetPerDay: Int = 1,
    val todayCount: Int = 0,
    val lastCheckInDate: String = "",
    val streakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val completedDatesCsv: String = "",
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val reminderEnabled: Boolean = false,
    val linkedTaskId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
