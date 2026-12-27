package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "AuthHelper"

internal fun Context?.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

private fun isConfigOrServerCancelError(message: String?): Boolean {
    if (message.isNullOrBlank()) return false
    val lower = message.lowercase()
    val configSignals = listOf("28444", "developer", "10:", "16:", "sha", "certificate", "mismatch", "reauth", "unconfigured", "network")
    return configSignals.any { lower.contains(it) }
}

suspend fun attemptAutoSignIn(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
) {
    if (auth.currentUser != null) return
    val activity = context.findActivity() ?: return
    val serverClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)

    try {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .setServerClientId(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        val response = credentialManager.getCredential(
            context = activity,
            request = request
        )
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            auth.signInWithCredential(firebaseCredential).await()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: GetCredentialCancellationException) {
        // Silent cancel during automatic sign-in attempt
    } catch (_: NoCredentialException) {
        // No previously authorized Google account available; stay on AuthScreen
    } catch (e: Exception) {
        Log.d(TAG, "Auto sign-in skipped: ${e.message}")
    }
}

suspend fun signInWithGoogleButton(
    context: Context,
    auth: FirebaseAuth = Firebase.auth,
    onLoadingChange: (Boolean) -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity()
    if (activity == null) {
        onError("Activity context unavailable")
        return
    }
    val serverClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)

    onLoadingChange(true)
    try {
        val googleOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleOption)
            .build()
        val response = credentialManager.getCredential(
            context = activity,
            request = request
        )
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            auth.signInWithCredential(firebaseCredential).await()
        } else {
            Log.e(TAG, "Unexpected credential type: ${credential.type}")
            onError("Tipe kredensial Google tidak didukung (${credential.type}).")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "GetCredentialCancellationException: ${e.message}", e)
        if (isConfigOrServerCancelError(e.message)) {
            onError("${e.message} (Periksa SHA-1 keystore & google-services.json)")
        }
        // Otherwise user dismissed the Google account picker
    } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google credential available", e)
        onError(e.localizedMessage ?: "Tidak ada akun Google yang tersedia di perangkat ini.")
    } catch (e: GoogleIdTokenParsingException) {
        Log.e(TAG, "Invalid Google ID token", e)
        onError(e.localizedMessage ?: "Token akun Google tidak valid.")
    } catch (e: GetCredentialException) {
        Log.e(TAG, "CredentialManager error: ${e.type} - ${e.message}", e)
        val msg = e.localizedMessage ?: e.type
        onError(if (isConfigOrServerCancelError(msg)) "$msg (Periksa SHA-1 keystore & google-services.json)" else msg)
    } catch (e: FirebaseAuthException) {
        Log.e(TAG, "FirebaseAuth error: ${e.errorCode} - ${e.message}", e)
        onError("[${e.errorCode}] ${e.localizedMessage ?: "Autentikasi Firebase gagal"}")
    } catch (e: Exception) {
        Log.e(TAG, "Firebase Google sign-in error", e)
        onError(e.localizedMessage ?: "Google Sign-In failed")
    } finally {
        onLoadingChange(false)
    }
}

suspend fun signOutFromGoogle(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
) {
    withContext(NonCancellable) {
        try {
            val credentialManager = CredentialManager.create(context.applicationContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: ClearCredentialException) {
            Log.w(TAG, "Failed to clear credential state", e)
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected error clearing credential state", e)
        } finally {
            auth.signOut()
        }
    }
}
