package com.example.todoapp.homework

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.todoapp.data.database.TodoDatabase
import com.example.todoapp.data.database.dao.TodoDao
import com.example.todoapp.data.database.entity.TodoEntity
import com.example.todoapp.data.database.entity.Priority
import com.example.todoapp.data.database.entity.SyncStatus
import com.example.todoapp.data.api.TodoApiService
import com.example.todoapp.data.network.NetworkManager
import com.example.todoapp.data.repository.CachedTodoRepository
import com.example.todoapp.core.idling.IdlingResourceProvider
import com.example.todoapp.domain.model.Todo
import com.example.todoapp.domain.model.TodoPriority
import com.example.todoapp.domain.model.TodoSyncStatus
import io.mockk.*
import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.Ignore
import org.junit.runner.RunWith
import java.util.Date

/**
 * Домашнее задание - Часть 1: Тестирование SQLite с in-memory базой данных
 * 
 * Цель: Научиться тестировать работу со списком задач используя in-memory Room DB
 * для быстрых и изолированных тестов без файловой системы.
 * 
 * ВАЖНО: В этом задании используется настоящая in-memory база данных Room,
 * что позволяет тестировать реальную логику работы с БД без использования файлов.
 */
@RunWith(AndroidJUnit4::class)
@Ignore("Убрать после реализации тестов из ДЗ")
class Task1_SQLiteMockTest {

    private lateinit var database: TodoDatabase
    private lateinit var todoDao: TodoDao
    private lateinit var mockApiService: TodoApiService
    private lateinit var mockNetworkManager: NetworkManager
    private lateinit var mockIdlingResource: IdlingResourceProvider
    private lateinit var repository: CachedTodoRepository
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, TodoDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        todoDao = database.todoDao()

        todoDao = database.todoDao()

        mockApiService = mockk()
        mockNetworkManager = mockk()
        mockIdlingResource = mockk()

        repository = CachedTodoRepository(
            todoDao = todoDao,
            apiService = mockApiService,
            networkManager = mockNetworkManager,
            idlingResource = mockIdlingResource
        )
    }
    
    @After
    fun tearDown() {
        database.close()
    }

    /**
     * Тест 1: Получение всех задач из in-memory БД
     * 
     * Ожидаемый результат:
     * - Вставить 3 задачи в реальную in-memory БД через DAO
     * - Вызвать repository.getAllTodos()
     * - Проверить что все 3 задачи присутствуют в результате
     * - Проверить корректность преобразования Entity в Domain модели
     */
    @Test
    fun `test getAllTodos returns all tasks from database`() = runTest {
        val tasks = listOf(
            TodoEntity(title = "Посмотреть урок", priority = Priority.HIGH, isCompleted = true, createdAt = Date(), updatedAt = Date(), syncStatus = SyncStatus.SYNCED),
            TodoEntity(title = "Сделать ДЗ", priority = Priority.NORMAL, isCompleted = false, createdAt = Date(), updatedAt = Date(), syncStatus = SyncStatus.LOCAL),
            TodoEntity(title = "Отправить отчет", priority = Priority.URGENT, isCompleted = true, createdAt = Date(), updatedAt = Date(), syncStatus = SyncStatus.PENDING)
        )

        todoDao.insertTodos(tasks)

        val result = repository.getAllTodos().first()

        assertEquals(tasks.size, result.size)

        result.forEachIndexed { index, todo ->
            assertEquals(tasks[index].title, todo.title)
            assertEquals(tasks[index].isCompleted, todo.isCompleted)
            assertEquals(tasks[index].priority, todo.priority)
        }
    }

    /**
     * Тест 2: Создание новой задачи без интернета
     * 
     * Ожидаемый результат:
     * - При отсутствии сети задача сохраняется локально
     * - Статус синхронизации = PENDING
     * - API не вызывается
     */
    @Test
    fun `test insertTodo saves locally when no network`() = runTest {

        val task = Todo(title = "Новая задача", priority = TodoPriority.NORMAL, isCompleted = false)
        coEvery { mockNetworkManager.isNetworkAvailable() } returns false

        repository.insertTodo(task)

        val saved = repository.getAllTodos().first()
        assertEquals(1, saved.size)
        assertEquals(task.title, saved[0].title)
        assertEquals(TodoSyncStatus.LOCAL, saved[0].syncStatus)
    }

    /**
     * Тест 3: Поиск задач по ключевому слову
     * 
     * Ожидаемый результат:
     * - Mock DAO возвращает задачи содержащие поисковый запрос
     * - Поиск регистронезависимый
     * - Возвращаются только подходящие задачи
     */
    @Test
    fun `test searchTodos returns filtered tasks`() = runTest {
        // Arrange
        val tasks = listOf(
            Todo(title = "Купить хлеб", priority = TodoPriority.LOW, isCompleted = false),
            Todo(title = "Купить молоко", priority = TodoPriority.NORMAL, isCompleted = true),
            Todo(title = "Приготовить обед", priority = TodoPriority.HIGH, isCompleted = false)
        )

        tasks.forEach { repository.insertTodo(it) }

        val result = repository.searchTodos("купить").first()

        assertEquals(2, result.size)
        assertTrue(result.all { it.title.lowercase().contains("купить") })
    }

    /**
     * Тест 4: Обновление статуса задачи (выполнено/не выполнено)
     * 
     * Ожидаемый результат:
     * - При вызове toggleCompletion статус меняется
     * - Обновляется время изменения
     * - Статус синхронизации меняется на PENDING
     */
    @Test
    fun `test toggleCompletion changes task status`() = runTest {
//        val task = Todo(title = "Задача", priority = TodoPriority.NORMAL, isCompleted = false)
//        repository.insertTodo(task)
//
//        coEvery { mockNetworkManager.isNetworkAvailable() } returns true
//
//        repository.toggleCompletion(task.id)
//
//        val updated = repository.getAllTodos().first()
//        assertTrue(updated.isCompleted)
//        assertEquals(TodoSyncStatus.PENDING, updated.syncStatus)
//        assertTrue(updated.updatedAt.after(task.updatedAt)) // Проверка обновления времени
    }

    /**
     * Тест 5: Получение статистики (количество активных/выполненных задач)
     * 
     * Ожидаемый результат:
     * - getActiveCount возвращает правильное количество активных задач
     * - getCompletedCount возвращает правильное количество выполненных задач
     */
    @Test
    fun `test getStatistics returns correct counts`() = runTest {
        // Arrange
        val tasks = listOf(
            Todo(title = "Задача 1", isCompleted = true, priority = TodoPriority.HIGH),
            Todo(title = "Задача 2", isCompleted = false, priority = TodoPriority.URGENT),
            Todo(title = "Задача 3", isCompleted = true, priority = TodoPriority.NORMAL)
        )

        tasks.forEach { repository.insertTodo(it) }

        // Act
        val active = repository.getActiveCount()
        val completed = repository.getCompletedCount()

        // Assert
        assertEquals(1, active)
        assertEquals(2, completed)
    }

    /**
     * Тест 6: Удаление выполненных задач
     * 
     * Ожидаемый результат:
     * - deleteCompletedTodos удаляет только выполненные задачи
     * - Активные задачи остаются в БД
     */
    @Test
    fun `test deleteCompletedTodos removes only completed tasks`() = runTest {
        // Arrange
        val tasks = listOf(
            Todo(title = "Задача 1", isCompleted = false, priority = TodoPriority.NORMAL),
            Todo(title = "Задача 2", isCompleted = true, priority = TodoPriority.HIGH),
            Todo(title = "Задача 3", isCompleted = true, priority = TodoPriority.URGENT)
        )

        tasks.forEach { repository.insertTodo(it) }

        // Act
        repository.deleteCompletedTodos()

        // Assert
        val remaining = repository.getAllTodos()
        assertEquals(1, remaining.count())
        assertEquals("Задача 1", remaining.first()[0].title)
    }

    /**
     * Тест 7: Фильтрация по приоритету
     * 
     * Ожидаемый результат:
     * - getTodosByPriority возвращает только задачи с указанным приоритетом
     */
    @Test
    fun `test getTodosByPriority returns filtered tasks`() = runTest {
        val tasks = listOf(
            Todo(title = "Задача LOW", priority = TodoPriority.LOW),
            Todo(title = "Задача HIGH", priority = TodoPriority.HIGH),
            Todo(title = "Задача URGENT", priority = TodoPriority.URGENT)
        )

        tasks.forEach { repository.insertTodo(it) }

        val result = repository.getTodosByPriority(TodoPriority.HIGH)

        assertEquals(1, result.count())
        assertEquals("Задача HIGH", result.first()[0].title)
    }
}