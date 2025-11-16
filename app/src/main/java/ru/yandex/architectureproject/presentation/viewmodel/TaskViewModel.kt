package ru.yandex.architectureproject.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.yandex.architectureproject.domain.AddTaskUseCase
import ru.yandex.architectureproject.domain.CompleteTaskUseCase
import ru.yandex.architectureproject.domain.DeleteTaskUseCase
import ru.yandex.architectureproject.domain.GetAllTasksUseCase
import ru.yandex.architectureproject.domain.IncompleteTaskUseCase
import ru.yandex.architectureproject.presentation.state.TaskAction
import ru.yandex.architectureproject.presentation.state.TaskAction.AddTask
import ru.yandex.architectureproject.presentation.state.TaskAction.DeleteTask
import ru.yandex.architectureproject.presentation.state.TaskAction.LoadTasks
import ru.yandex.architectureproject.presentation.state.TaskAction.UpdateTaskStatus
import ru.yandex.architectureproject.presentation.state.TaskState

class TaskViewModel(
    private val addTaskUseCase: AddTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val getAllTasksUseCase: GetAllTasksUseCase,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val incompleteTaskUseCase: IncompleteTaskUseCase,
    private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {
    private val _state = MutableStateFlow<TaskState>(TaskState.Loading)
    val state: StateFlow<TaskState> = _state.asStateFlow()
    private val taskForDeletionJobMap: MutableMap<Int, Job?> = mutableMapOf()

    init {
        reduce(LoadTasks)
    }

    fun reduce(action: TaskAction) {
        viewModelScope.launch {
            when (action) {
                LoadTasks -> loadTasks()
                is AddTask -> addTaskUseCase.invoke(action.task)
                is UpdateTaskStatus -> handleUpdateTaskStatusAction(action)
                is DeleteTask -> deleteTaskUseCase.invoke(action.taskId)
            }
        }
    }

    private suspend fun handleUpdateTaskStatusAction(action: UpdateTaskStatus) {
        val taskId = action.taskId
        if (action.isDone) {
            val job = viewModelScope.launch { completeTaskUseCase(taskId) }
            taskForDeletionJobMap[taskId] = job
        } else {
            taskForDeletionJobMap.remove(taskId)?.cancel()
            incompleteTaskUseCase(taskId)
        }
    }

    private suspend fun loadTasks() {
        withContext(ioDispatcher) {
            getAllTasksUseCase()
                .distinctUntilChanged()
                .onStart { _state.value = TaskState.Loading }
                .catch { e -> _state.value = TaskState.Error(e.message ?: "Ошибка загрузки") }
                .collect { tasks -> _state.value = TaskState.Loaded(tasks) }
        }
    }
}
