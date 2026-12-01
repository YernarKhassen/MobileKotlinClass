package kz.khasen.taskmanager.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteTodo(
    @SerialName("userId") val userId: Int,
    @SerialName("id") val id: Int,
    @SerialName("title") val title: String,
    @SerialName("completed") val completed: Boolean
)

@Serializable
data class RemoteUser(
    @SerialName("id") val id: Int,
    @SerialName("name") val name: String,
    @SerialName("username") val username: String,
    @SerialName("email") val email: String,
    @SerialName("company") val company: RemoteCompany
)

@Serializable
data class RemoteCompany(
    @SerialName("name") val name: String,
    @SerialName("catchPhrase") val catchPhrase: String = ""
)
