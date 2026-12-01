package kz.khasen.taskmanager

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kz.khasen.taskmanager.data.ImportRepository
import kz.khasen.taskmanager.data.TaskRepository
import kz.khasen.taskmanager.data.remote.RetrofitClient
import kz.khasen.taskmanager.data.local.AppDatabase

class TaskManagerApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.get(this) }
    val repository: TaskRepository by lazy { TaskRepository(database) }
    val importRepository: ImportRepository by lazy { ImportRepository(RetrofitClient.todoApi, repository) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch { repository.seedIfEmpty() }
    }
}
