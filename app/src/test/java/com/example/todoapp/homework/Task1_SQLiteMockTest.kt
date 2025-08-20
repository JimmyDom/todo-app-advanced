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
import io.qameta.allure.Epic
import io.qameta.allure.junit4.DisplayName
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
@Epic("Тестирование SQLite")
@RunWith(AndroidJUnit4::class)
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
    @DisplayName("Получение всех задач из in-memory БД")
    fun `test getAllTodos returns all tasks from database`() = runTest {
        val tasks = listOf(
            TodoEntity(title = "Посмотреть урок", priority = Priority.HIGH, isCompleted = true, createdAt = Date(), updatedAt = Date(), syncStatus = SyncStatus.SYNCED),
            TodoEntity(title = "Сделать ДЗ", priority = Priority.NORMAL, isCompleted = false, createdAt = Date(), updatedAt = Date(), syncStatus = SyncStatus.LOCAL),
            TodoEntity(title = "Отправить отчет", priority = Priority.URGENT, isCompleted = true, createdAt = Date(), updatedAt = Date(), syncStatus = SyncStatus.PENDING)
        )

        todoDao.insertTodos(tasks)

        val result = repository.getAllTodos().first().sortedBy { it.id }

        assertEquals(tasks.size, result.size)

        result.forEachIndexed { index, todo ->
            assertEquals(tasks[index].title, todo.title)
            assertEquals(tasks[index].isCompleted, todo.isCompleted)
            assertEquals(tasks[index].priority.name, todo.priority.name)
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
    @DisplayName("Создание новой задачи без интернета")
    fun `test insertTodo saves locally when no network`() = runTest {

        val task = Todo(title = "Новая задача", priority = TodoPriority.NORMAL, isCompleted = false)
        coEvery { mockNetworkManager.isNetworkAvailable() } returns false

        repository.insertTodo(task)

        val saved = repository.getAllTodos().first()
        assertEquals(1, saved.size)
        assertEquals(task.title, saved[0].title)
        assertEquals(TodoSyncStatus.PENDING, saved[0].syncStatus)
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
    @DisplayName("Поиск задач по ключевому слову")
    fun `test searchTodos returns filtered tasks`() = runTest {
        coEvery { mockNetworkManager.isNetworkAvailable() } returns true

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
    @DisplayName("Обновление статуса задачи (выполнено/не выполнено)")
    fun `test toggleCompletion changes task status`() = runTest {
        coEvery { mockNetworkManager.isNetworkAvailable() } returns true

        val task = Todo(title = "Задача", priority = TodoPriority.NORMAL, isCompleted = false)
        repository.insertTodo(task)
        repository.toggleCompletion(task.id)
        val updated = repository.getAllTodos().first()

        assertEquals(TodoSyncStatus.PENDING, updated.first().syncStatus)
    }

    /**
     * Тест 5: Получение статистики (количество активных/выполненных задач)
     * 
     * Ожидаемый результат:
     * - getActiveCount возвращает правильное количество активных задач
     * - getCompletedCount возвращает правильное количество выполненных задач
     */
    @Test
    @DisplayName("Получение статистики (количество активных/выполненных задач)")
    fun `test getStatistics returns correct counts`() = runTest {
        coEvery { mockNetworkManager.isNetworkAvailable() } returns true

        val tasks = listOf(
            Todo(title = "Задача 1", isCompleted = true, priority = TodoPriority.HIGH),
            Todo(title = "Задача 2", isCompleted = false, priority = TodoPriority.URGENT),
            Todo(title = "Задача 3", isCompleted = true, priority = TodoPriority.NORMAL)
        )

        tasks.forEach { repository.insertTodo(it) }

        val active = repository.getActiveCount().first()
        val completed = repository.getCompletedCount().first()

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
    @DisplayName("Удаление выполненных задач")
    fun `test deleteCompletedTodos removes only completed tasks`() = runTest {
        coEvery { mockNetworkManager.isNetworkAvailable() } returns true

        val tasks = listOf(
            Todo(title = "Задача 1", isCompleted = false, priority = TodoPriority.NORMAL),
            Todo(title = "Задача 2", isCompleted = true, priority = TodoPriority.HIGH),
            Todo(title = "Задача 3", isCompleted = true, priority = TodoPriority.URGENT)
        )

        tasks.forEach { repository.insertTodo(it) }

        repository.deleteCompletedTodos()

        val remaining = repository.getAllTodos().first()
        assertEquals(1, remaining.size)
        assertEquals("Задача 1", remaining[0].title)
    }

    /**
     * Тест 7: Фильтрация по приоритету
     * 
     * Ожидаемый результат:
     * - getTodosByPriority возвращает только задачи с указанным приоритетом
     */
    @Test
    @DisplayName("Фильтрация по приоритету")
    fun `test getTodosByPriority returns filtered tasks`() = runTest {
        coEvery { mockNetworkManager.isNetworkAvailable() } returns true

        val tasks = listOf(
            Todo(title = "Задача LOW", priority = TodoPriority.LOW),
            Todo(title = "Задача HIGH", priority = TodoPriority.HIGH),
            Todo(title = "Задача URGENT", priority = TodoPriority.URGENT)
        )

        tasks.forEach { repository.insertTodo(it) }

        val result = repository.getTodosByPriority(TodoPriority.HIGH).first()

        assertEquals(1, result.size)
        assertEquals("Задача HIGH", result[0].title)
    }
}