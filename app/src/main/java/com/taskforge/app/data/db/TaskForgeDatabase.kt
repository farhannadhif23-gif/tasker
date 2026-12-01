package com.taskforge.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.taskforge.app.data.model.HabitEntity
import com.taskforge.app.data.model.ProfileEntity
import com.taskforge.app.data.model.ProjectEntity
import com.taskforge.app.data.model.RunLogEntity
import com.taskforge.app.data.model.TaskEntity
import com.taskforge.app.data.model.VariableEntity

@Database(
    entities = [
        ProjectEntity::class,
        ProfileEntity::class,
        TaskEntity::class,
        VariableEntity::class,
        RunLogEntity::class,
        HabitEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class TaskForgeDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun profileDao(): ProfileDao
    abstract fun taskDao(): TaskDao
    abstract fun variableDao(): VariableDao
    abstract fun runLogDao(): RunLogDao
    abstract fun habitDao(): HabitDao

    companion object {
        @Volatile
        private var INSTANCE: TaskForgeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE profiles ADD COLUMN constraintsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE profiles ADD COLUMN constraintMode TEXT NOT NULL DEFAULT 'ALL'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `habits` (
                        `id` TEXT NOT NULL,
                        `projectId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `targetPerDay` INTEGER NOT NULL,
                        `todayCount` INTEGER NOT NULL,
                        `lastCheckInDate` TEXT NOT NULL,
                        `streakDays` INTEGER NOT NULL,
                        `bestStreakDays` INTEGER NOT NULL,
                        `completedDatesCsv` TEXT NOT NULL,
                        `reminderHour` INTEGER NOT NULL,
                        `reminderMinute` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL,
                        `linkedTaskId` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): TaskForgeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TaskForgeDatabase::class.java,
                    "taskforge.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
