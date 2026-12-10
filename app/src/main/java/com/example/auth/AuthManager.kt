package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlin.math.abs

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

data class GoogleAuthOutcome(
    val user: FirebaseUser?,
    val isNewUser: Boolean
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object AuthManager {
    private const val TAG = "Auth"

    fun isLikelyNewAccount(user: FirebaseUser?): Boolean {
        val meta = user?.metadata ?: return false
        return abs(meta.creationTimestamp - meta.lastSignInTimestamp) < 10_000L
    }

    fun getPrimaryProviderLabel(user: FirebaseUser?): String {
        if (user == null) return "Guest"
        val providers = user.providerData.map { it.providerId }
        return when {
            providers.contains(GoogleAuthProvider.PROVIDER_ID) -> "Google Account"
            providers.contains("password") -> "Email & Password"
            else -> "Zing Account"
        }
    }

    fun signInWithGoogle(
        context: Context,
        scope: CoroutineScope,
        clearPreviousSelection: Boolean = true,
        onSuccess: (GoogleAuthOutcome) -> Unit,
        onCancelled: () -> Unit,
        onError: (String) -> Unit
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onError("Google Sign-In is currently unavailable on this build.")
            return
        }
        if (clientId.isBlank()) {
            onError("Google Sign-In is currently unavailable.")
            return
        }

        val activityContext = context.findActivity() ?: context
        val credentialManager = CredentialManager.create(activityContext)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                if (clearPreviousSelection) {
                    runCatching {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    }
                }
                val cred = credentialManager.getCredential(activityContext, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val authResult = Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    val isNew = authResult.additionalUserInfo?.isNewUser ?: isLikelyNewAccount(authResult.user)
                    onSuccess(GoogleAuthOutcome(user = authResult.user, isNewUser = isNew))
                } else {
                    onError("Unable to verify Google account credential.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onCancelled()
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No Google credentials found on device: ${e.message}", e)
                onError("No Google account found on this device. Add a Google account in device Settings and try again.")
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential Manager error", e)
                onError(e.errorMessage?.toString() ?: e.localizedMessage ?: "Unable to open Google account chooser.")
            } catch (e: FirebaseNetworkException) {
                Log.e(TAG, "Firebase Auth network error", e)
                onError("Network error while signing in. Check your internet connection and try again.")
            } catch (e: FirebaseAuthException) {
                Log.e(TAG, "Firebase Auth error (${e.errorCode})", e)
                onError(friendlyAuthError(e))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onError(e.localizedMessage ?: "Sign in failed. Please try again.")
            }
        }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        scope: CoroutineScope,
        onSuccess: (GoogleAuthOutcome) -> Unit,
        onError: (String) -> Unit
    ) {
        scope.launch {
            try {
                val result = Firebase.auth.signInWithEmailAndPassword(email.trim(), password).await()
                onSuccess(GoogleAuthOutcome(user = result.user, isNewUser = false))
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNetworkException) {
                onError("No internet connection. Check your network and try again.")
            } catch (e: FirebaseAuthException) {
                onError(friendlyAuthError(e))
            } catch (e: Exception) {
                onError("Unable to sign in right now. Please try again.")
            }
        }
    }

    fun signUpWithEmail(
        displayName: String,
        email: String,
        password: String,
        scope: CoroutineScope,
        onSuccess: (GoogleAuthOutcome) -> Unit,
        onError: (String) -> Unit
    ) {
        scope.launch {
            try {
                val result = Firebase.auth.createUserWithEmailAndPassword(email.trim(), password).await()
                val cleanName = displayName.trim().take(80)
                if (cleanName.isNotEmpty()) {
                    runCatching {
                        result.user?.updateProfile(
                            UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                        )?.await()
                    }
                }
                onSuccess(GoogleAuthOutcome(user = result.user, isNewUser = true))
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNetworkException) {
                onError("No internet connection. Check your network and try again.")
            } catch (e: FirebaseAuthException) {
                onError(friendlyAuthError(e))
            } catch (e: Exception) {
                onError("Unable to create your account right now. Please try again.")
            }
        }
    }

    fun sendPasswordReset(
        email: String,
        scope: CoroutineScope,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        scope.launch {
            try {
                Firebase.auth.sendPasswordResetEmail(email.trim()).await()
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseNetworkException) {
                onError("No internet connection. Check your network and try again.")
            } catch (e: FirebaseAuthException) {
                onError(friendlyAuthError(e))
            } catch (e: Exception) {
                onError("Unable to send password reset email right now. Please try again.")
            }
        }
    }

    private fun friendlyAuthError(e: FirebaseAuthException): String = when (e.errorCode) {
        "ERROR_INVALID_EMAIL" -> "Please enter a valid email address."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "Incorrect email or password. Please try again."
        "ERROR_USER_NOT_FOUND" -> "No account was found for that email address."
        "ERROR_EMAIL_ALREADY_IN_USE" -> "An account already exists with that email address."
        "ERROR_WEAK_PASSWORD" -> "Please choose a stronger password."
        "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Please wait a moment and try again."
        "ERROR_OPERATION_NOT_ALLOWED" -> "Email sign-in is currently unavailable. Please use Continue with Google above."
        "ERROR_USER_DISABLED" -> "This account is currently disabled."
        else -> e.localizedMessage ?: "Authentication could not be completed. Please try again."
    }

    fun signOut(
        context: Context,
        scope: CoroutineScope,
        onBeforeAuthSignOut: suspend () -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        val credentialManager = CredentialManager.create(context.applicationContext)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    onBeforeAuthSignOut()
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Credential state clear warning: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    onComplete()
                }
            }
        }
    }
}
