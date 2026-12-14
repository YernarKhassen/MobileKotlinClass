package kz.khasen.skyspotter.data.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kz.khasen.skyspotter.model.UserProfile
import java.io.IOException

sealed interface AuthState {
    data object Loading : AuthState
    data object Guest : AuthState
    data class SignedIn(val uid: String, val email: String) : AuthState
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val message: String) : AuthResult
}

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    val authState: Flow<AuthState> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            trySend(fa.currentUser?.let { AuthState.SignedIn(it.uid, it.email ?: "") } ?: AuthState.Guest)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    val currentUser: FirebaseUser? get() = auth.currentUser
    val currentUid: String? get() = auth.currentUser?.uid

    suspend fun signUp(email: String, password: String, displayName: String, homeCity: String): AuthResult = try {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: return AuthResult.Failure("Account was not created")
        val now = System.currentTimeMillis()
        firestore.collection("users").document(user.uid).set(
            mapOf(
                "email" to user.email,
                "displayName" to displayName.trim(),
                "homeCity" to homeCity.trim(),
                "createdAt" to now,
                "sightingsSynced" to 0,
                "lastSyncAt" to null
            )
        ).await()
        AuthResult.Success
    } catch (e: Exception) {
        AuthResult.Failure(mapError(e))
    }

    suspend fun signIn(email: String, password: String): AuthResult = try {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        AuthResult.Success
    } catch (e: Exception) {
        AuthResult.Failure(mapError(e))
    }

    fun signOut() {
        auth.signOut()
    }

    fun observeProfile(uid: String): Flow<Result<UserProfile?>> = callbackFlow {
        val registration = firestore.collection("users").document(uid).addSnapshotListener { snapshot, error ->
            when {
                error != null -> trySend(Result.failure(error))
                snapshot == null || !snapshot.exists() -> trySend(Result.success(null))
                else -> trySend(
                    Result.success(
                        UserProfile(
                            uid = uid,
                            email = snapshot.getString("email") ?: auth.currentUser?.email ?: "",
                            displayName = snapshot.getString("displayName") ?: "",
                            homeCity = snapshot.getString("homeCity") ?: "",
                            createdAt = snapshot.getLong("createdAt") ?: 0L,
                            sightingsSynced = (snapshot.getLong("sightingsSynced") ?: 0L).toInt(),
                            lastSyncAt = snapshot.getLong("lastSyncAt")
                        )
                    )
                )
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun updateProfile(uid: String, displayName: String, homeCity: String): AuthResult = try {
        firestore.collection("users").document(uid)
            .update(mapOf("displayName" to displayName.trim(), "homeCity" to homeCity.trim())).await()
        AuthResult.Success
    } catch (e: Exception) {
        AuthResult.Failure(mapError(e))
    }

    suspend fun uploadSighting(uid: String, localId: Long, data: Map<String, Any?>): String {
        val doc = firestore.collection("users").document(uid).collection("sightings").document("local-$localId")
        doc.set(data).await()
        return doc.id
    }

    suspend fun bumpSyncStats(uid: String, uploaded: Int) {
        firestore.collection("users").document(uid).update(
            mapOf("sightingsSynced" to FieldValue.increment(uploaded.toLong()), "lastSyncAt" to System.currentTimeMillis())
        ).await()
    }

    private fun mapError(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "Password is too weak (minimum 6 characters)"
        is FirebaseAuthInvalidCredentialsException -> "Email or password is incorrect"
        is FirebaseAuthInvalidUserException -> "No account with this email"
        is FirebaseAuthUserCollisionException -> "An account with this email already exists"
        is FirebaseAuthException -> e.message ?: "Authentication failed"
        is FirebaseFirestoreException -> "Profile service error: ${e.code.name.lowercase().replace('_', ' ')}"
        is IOException -> "No internet connection"
        else -> if (e.message?.contains("network", ignoreCase = true) == true) "No internet connection" else (e.message ?: "Something went wrong")
    }
}
