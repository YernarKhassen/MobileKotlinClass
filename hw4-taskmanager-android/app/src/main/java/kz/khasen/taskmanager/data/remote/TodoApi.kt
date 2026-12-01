package kz.khasen.taskmanager.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface TodoApi {
    @GET("todos")
    suspend fun getTodos(@Query("_limit") limit: Int = 40): List<RemoteTodo>

    @GET("users")
    suspend fun getUsers(): List<RemoteUser>
}
