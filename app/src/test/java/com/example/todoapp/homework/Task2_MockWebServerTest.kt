package com.example.todoapp.homework

import com.example.todoapp.data.api.TodoApiService
import com.example.todoapp.data.model.TodoDto
import com.google.gson.Gson
import io.qameta.allure.junit4.DisplayName
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.Assert.*
import org.junit.Ignore
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * Домашнее задание - Часть 2: Тестирование API с MockWebServer
 *
 * Цель: Научиться тестировать сетевые запросы с помощью MockWebServer
 * для проверки корректности работы API без реального сервера.
 *
 * ЗАДАНИЕ:
 * 1. Инициализируйте MockWebServer в методе setup()
 * 2. Создайте и настройте Retrofit с MockWebServer URL
 * 3. Создайте экземпляр TodoApiService
 * 4. Не забудьте остановить MockWebServer в tearDown()
 *
 * Документация MockWebServer: https://github.com/square/okhttp/tree/master/mockwebserver
 */

class Task2_MockWebServerTest {

    private lateinit var server: MockWebServer
    private lateinit var apiService: TodoApiService
    private lateinit var gson: Gson

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()

        gson = Gson()

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .addHeader("Accept", "application/json")
                    .build()
                chain.proceed(request)
            }
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(2, TimeUnit.SECONDS)
            .writeTimeout(2, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

        apiService = retrofit.create(TodoApiService::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    /**
     * Тест 1: GET запрос - получение всех задач
     *
     *
     * Ожидаемый результат:
     * - MockWebServer возвращает список из 3 задач
     * - Проверить корректность десериализации
     * - Проверить что запрос был GET /todos
     *
     * ВАЖНО: Сначала реализуйте инициализацию в setup()!
     */
    @Test
    @DisplayName("Тест 1: GET запрос - получение всех задач")
    fun `test GET all todos returns list of tasks`() = runTest {
        val currentTime = System.currentTimeMillis()
        val testTodos = listOf(
            TodoDto(
                "remote-1",
                1L,
                100,
                "Задача 1",
                "Описание 1",
                false,
                "HIGH",
                "Работа",
                currentTime + 86400000,
                currentTime,
                currentTime,
                "PENDING"
            ),
            TodoDto(
                "remote-2",
                2L,
                100,
                "Задача 2",
                "Описание 2",
                true,
                "NORMAL",
                "Личное",
                currentTime + 172800000,
                currentTime,
                currentTime,
                "SYNCED"
            ),
            TodoDto(
                "remote-3",
                3L,
                101,
                "Задача 3",
                "Описание 3",
                false,
                "LOW",
                "Образование",
                currentTime + 259200000,
                currentTime,
                currentTime,
                "LOCAL"
            )
        )

        server.enqueue(MockResponse().setResponseCode(200).setBody(gson.toJson(testTodos)))

        val response = apiService.getAllTodos()
        val result = response.body()

        assertTrue(response.isSuccessful)
        assertEquals(3, result?.size)

        result?.forEachIndexed { index, todo ->
            assertEquals(testTodos[index].title, todo.title)
            assertEquals(testTodos[index].completed, todo.completed)
            assertEquals(testTodos[index].priority, todo.priority)
            assertEquals(testTodos[index].id, todo.id)
        }

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/todos", request.path)
    }

    /**
     * Тест 2: GET запрос - получение задачи по ID
     *
     *
     * Ожидаемый результат:
     * - MockWebServer возвращает одну задачу
     * - Проверить что запрос содержит правильный ID в пути
     */
    @Test
    @DisplayName("Тест 2: GET запрос - получение задачи по ID")
    fun `test GET todo by id returns single task`() = runTest {
        val todo = TodoDto(
            "remote-5",
            5L,
            100,
            "Тестовая задача",
            "Описание",
            false,
            "URGENT",
            "Важное",
            null,
            0,
            0,
            "PENDING"
        )
        server.enqueue(MockResponse().setBody(gson.toJson(todo)))

        val result = apiService.getTodoById("remote-5").body()

        // Assert
        assertEquals(todo.id, result?.id)
        assertEquals(todo.title, result?.title)
        assertEquals(todo.priority, result?.priority)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/todos/remote-5", request.path)
    }

    /**
     * Тест 3: POST запрос - создание новой задачи
     *
     *
     * Ожидаемый результат:
     * - MockWebServer возвращает созданную задачу с присвоенным ID
     * - Проверить что в запросе передается правильный JSON
     * - Проверить заголовок Content-Type
     */
    @Test
    @DisplayName("Тест 3: POST запрос - создание новой задачи")
    fun `test POST creates new todo and returns it with id`() = runTest {
        val newTodo = TodoDto(
            null,
            null,
            100,
            "Новая задача",
            "Описание",
            false,
            "NORMAL",
            "Работа",
            null,
            0,
            0,
            "LOCAL"
        )
        val createdTodo = TodoDto(
            "remote-100",
            100L,
            100,
            "Новая задача",
            "Описание",
            false,
            "NORMAL",
            "Работа",
            null,
            0,
            0,
            "LOCAL"
        )

        server.enqueue(MockResponse().setResponseCode(201).setBody(gson.toJson(createdTodo)))

        val response = apiService.createTodo(newTodo)
        val result = response.body()

        assertTrue(response.isSuccessful)
        assertEquals(201, response.code())
        assertEquals(createdTodo.id, result?.id)
        assertEquals(createdTodo.title, result?.title)
        assertEquals(createdTodo.priority, result?.priority)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/todos", request.path)
        assertEquals("application/json; charset=UTF-8", request.getHeader("Content-Type"))
    }

    /**
     * Тест 4: PUT запрос - обновление существующей задачи
     *
     *
     * Ожидаемый результат:
     * - MockWebServer возвращает обновленную задачу
     * - Проверить что запрос содержит ID в пути и обновленные данные в теле
     */
    @Test
    @DisplayName("Тест 4: PUT запрос - обновление существующей задачи")
    fun `test PUT updates existing todo`() = runTest {
        val updatedTodo = TodoDto(
            "remote-1",
            1L,
            100,
            "Обновленная задача",
            "Новое описание",
            true,
            "HIGH",
            "Работа",
            null,
            0,
            System.currentTimeMillis(),
            "PENDING"
        )
        server.enqueue(MockResponse().setBody(gson.toJson(updatedTodo)))

        val response = apiService.updateTodo("remote-1", updatedTodo)
        val result = response.body()

        assertTrue(response.isSuccessful)
        assertEquals(updatedTodo.title, result?.title)
        assertEquals(updatedTodo.completed, result?.completed)
        assertEquals(updatedTodo.priority, result?.priority)

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/todos/remote-1", request.path)
    }

    /**
     * Тест 5: DELETE запрос - удаление задачи
     *
     *
     * Ожидаемый результат:
     * - MockWebServer возвращает 204 No Content
     * - Проверить что запрос DELETE с правильным путем
     */
    @Test
    @DisplayName("Тест 5: DELETE запрос - удаление задачи")
    fun `test DELETE removes todo`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))

        val response = apiService.deleteTodo("remote-5")

        assertTrue(response.isSuccessful)
        assertEquals(204, response.code())

        val request = server.takeRequest()
        assertEquals("DELETE", request.method)
        assertEquals("/todos/remote-5", request.path)
    }

    /**
     * Тест 6: Обработка ошибок - 404 Not Found
     *
     *
     * Ожидаемый результат:
     * - При получении 404 response.isSuccessful = false
     * - response.code() = 404
     */
    @Test
    @DisplayName("Тест 6: Обработка ошибок - 404 Not Found")
    fun `test handles 404 error correctly`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{\"error\": \"Not Found\"}"))

        val response = apiService.getTodoById("999")

        assertFalse(response.isSuccessful)
        assertEquals(404, response.code())
    }

    /**
     * Тест 7: Таймаут запроса
     *
     *
     * Ожидаемый результат:
     * - При задержке ответа больше таймаута выбрасывается исключение
     */
    @Test(expected = Exception::class)
    @DisplayName("Тест 7: Таймаут запроса")
    fun `test request timeout throws exception`() = runTest {
        val client = OkHttpClient.Builder()
            .connectTimeout(1, TimeUnit.MILLISECONDS)
            .readTimeout(1, TimeUnit.MILLISECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

        val api = retrofit.create(TodoApiService::class.java)

        server.enqueue(MockResponse().setBodyDelay(5, TimeUnit.SECONDS).setBody("[]"))

        api.getAllTodos()
    }

    /**
     * Тест 8: Проверка заголовков запроса
     *
     *
     * Ожидаемый результат:
     * - Проверить что в запросе есть User-Agent
     * - Проверить что Accept содержит application/json
     */
    @Test
    @DisplayName("Тест 8: Проверка заголовков запроса")
    fun `test request contains correct headers`() = runTest {
        server.enqueue(MockResponse().setBody("[]"))

        apiService.getAllTodos()

        val request = server.takeRequest()
        assertNotNull(request.getHeader("User-Agent"))
        assertEquals("application/json", request.getHeader("Accept"))
    }

    /**
     * Тест 9: Батчевая синхронизация
     *
     *
     * Ожидаемый результат:
     * - POST /todos/batch отправляет список задач
     * - Возвращает список синхронизированных задач с ID
     */
    @Test
    @DisplayName("Тест 9: Батчевая синхронизация")
    fun `test batch sync sends multiple todos`() = runTest {
        val todosToSync = listOf(
            TodoDto(null, 1L, 100, "Задача 1", null, false, "NORMAL", null, null, 0, 0, "PENDING"),
            TodoDto(null, 2L, 100, "Задача 2", null, true, "HIGH", null, null, 0, 0, "PENDING")
        )

        val syncedTodos = listOf(
            TodoDto("remote-1", 1L, 100, "Задача 1", null, false, "NORMAL", null, null, 0, 0, "SYNCED"),
            TodoDto("remote-2", 2L, 100, "Задача 2", null, true, "HIGH", null, null, 0, 0, "SYNCED")
        )

        server.enqueue(MockResponse().setBody(gson.toJson(syncedTodos)))

        val response = apiService.syncTodos(todosToSync)
        val result = response.body()

        assertTrue(response.isSuccessful)
        assertEquals(2, result?.size)
        assertEquals("SYNCED", result?.get(0)?.syncStatus)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/todos/batch", request.path)
    }
}