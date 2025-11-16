package ru.yandex.architectureproject.domain

import kotlinx.coroutines.delay
import ru.yandex.architectureproject.data.repository.TaskRepository

class CompleteTaskUseCase(
    private val repository: TaskRepository,
) {
    suspend operator fun invoke(taskId: Int) {
        repository.completeTask(taskId)
        delay(DELETE_TASK_DELAY_IN_MILLIS)
        repository.deleteTask(taskId)
    }

    private companion object {
        const val DELETE_TASK_DELAY_IN_MILLIS = 10_000L
    }
}
