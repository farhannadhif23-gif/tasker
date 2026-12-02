package com.taskforge.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.ProjectEntity
import com.taskforge.app.data.model.RunLogEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.VariableEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY createdAt ASC")
    suspend fun getAll(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(projects: List<ProjectEntity>)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM projects")
    suspend fun clearAll()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY priority DESC, name ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE projectId = :projectId ORDER BY priority DESC, name ASC")
    fun observeByProject(projectId: String): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY priority DESC, name ASC")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE enabled = 1 ORDER BY priority DESC")
    suspend fun getEnabled(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(profiles: List<ProfileEntity>)

    @Update
    suspend fun update(profile: ProfileEntity)

    @Query("UPDATE profiles SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE profiles SET isCurrentlyActive = :active, lastTriggeredAt = :triggeredAt WHERE id = :id")
    suspend fun updateRuntimeState(id: String, active: Boolean, triggeredAt: Long)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM profiles WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: String)

    @Query("DELETE FROM profiles")
    suspend fun clearAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isFavorite DESC, updatedAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE projectId = :projectId ORDER BY isFavorite DESC, name ASC")
    fun observeByProject(projectId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY isFavorite DESC, name ASC")
    suspend fun getAll(): List<TaskEntity>

    @Query("UPDATE tasks SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: String)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface VariableDao {
    @Query("SELECT * FROM variables ORDER BY name ASC")
    fun observeAll(): Flow<List<VariableEntity>>

    @Query("SELECT * FROM variables ORDER BY name ASC")
    suspend fun getAll(): List<VariableEntity>

    @Query("SELECT * FROM variables WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): VariableEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(variable: VariableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(variables: List<VariableEntity>)

    @Query("DELETE FROM variables WHERE name = :name")
    suspend fun deleteByName(name: String)

    @Query("DELETE FROM variables WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: String)

    @Query("DELETE FROM variables")
    suspend fun clearAll()
}

@Dao
interface RunLogDao {
    @Query("SELECT * FROM run_logs ORDER BY timestamp DESC, id DESC LIMIT 500")
    fun observeRecent(): Flow<List<RunLogEntity>>

    @Insert
    suspend fun insert(log: RunLogEntity)

    @Query("DELETE FROM run_logs WHERE id NOT IN (SELECT id FROM run_logs ORDER BY timestamp DESC, id DESC LIMIT 500)")
    suspend fun pruneOld()

    @Query("DELETE FROM run_logs")
    suspend fun clearAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY createdAt ASC")
    suspend fun getAll(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): HabitEntity?

    @Query("SELECT * FROM habits WHERE LOWER(title) LIKE '%' || LOWER(:title) || '%' LIMIT 1")
    suspend fun getByTitle(title: String): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(habit: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(habits: List<HabitEntity>)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM habits WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: String)

    @Query("DELETE FROM habits")
    suspend fun clearAll()
}
