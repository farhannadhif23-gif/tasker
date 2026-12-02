package com.taskforge.app.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.taskforge.app.TaskForgeApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class TaskForgeQuickTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    override fun onStartListening() {
        super.onStartListening()
        tileScope.launch {
            val app = application as? TaskForgeApp ?: return@launch
            val tasks = app.container.repository.getAllTasks()
            val preferred = tasks.firstOrNull { it.isFavorite } ?: tasks.firstOrNull()
            qsTile?.apply {
                label = preferred?.name ?: "TaskForge"
                state = if (app.container.stateHolder.state.value.isServiceRunning) {
                    Tile.STATE_ACTIVE
                } else {
                    Tile.STATE_INACTIVE
                }
                updateTile()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        tileScope.launch {
            val app = application as? TaskForgeApp ?: return@launch
            val tasks = app.container.repository.getAllTasks()
            val preferred = tasks.firstOrNull { it.isFavorite } ?: tasks.firstOrNull()
            if (preferred != null) {
                app.container.taskExecutor.executeTask(
                    task = preferred,
                    sourceType = "QUICK_TILE",
                    sourceName = preferred.name
                )
            }
        }
    }
}
