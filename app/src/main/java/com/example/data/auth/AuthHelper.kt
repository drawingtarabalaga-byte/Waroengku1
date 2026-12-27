package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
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
import java.security.MessageDigest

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

@Suppress("DEPRECATION")
internal fun getAppSigningSha1(context: Context): String {
    return try {
        val pm = context.packageManager
        val pkgName = context.packageName
        val signatureBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = pkgInfo.signingInfo
            val sig = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners?.firstOrNull()
            } else {
                signingInfo?.signingCertificateHistory?.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            val pkgInfo = pm.getPackageInfo(pkgName, PackageManager.GET_SIGNATURES)
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
        if (signatureBytes == null) {
            "TIDAK_DITEMUKAN"
        } else {
            val md = MessageDigest.getInstance("SHA-1")
            val digest = md.digest(signatureBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }
    } catch (e: Exception) {
        "ERROR(${e.javaClass.simpleName})"
    }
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
    onStatusChange: (String) -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity()
    if (activity == null) {
        onError("Activity context unavailable")
        return
    }
    val serverClientId = context.getString(R.string.default_web_client_id)
    val credentialManager = CredentialManager.create(activity)
    val sha1 = getAppSigningSha1(activity)

    onLoadingChange(true)
    onStatusChange("Membuka pemilih akun Google...")
    try {
        val response = try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            credentialManager.getCredential(context = activity, request = request)
        } catch (e: NoCredentialException) {
            Log.w(TAG, "GetSignInWithGoogleOption NoCredentialException, trying GetGoogleIdOption", e)
            onStatusChange("Mencoba metode masuk Google alternatif...")
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .setServerClientId(serverClientId)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            credentialManager.getCredential(context = activity, request = fallbackRequest)
        } catch (e: GetCredentialUnsupportedException) {
            Log.w(TAG, "GetSignInWithGoogleOption unsupported, trying GetGoogleIdOption", e)
            onStatusChange("Mencoba metode masuk Google alternatif...")
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .setServerClientId(serverClientId)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            credentialManager.getCredential(context = activity, request = fallbackRequest)
        }

        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            onStatusChange("Memverifikasi akun ke server...")
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            if (authResult.user == null) {
                onError("Login Google selesai, tetapi sesi pengguna kosong.\nSHA-1 APK: $sha1")
            } else {
                onStatusChange("Berhasil masuk, memuat data...")
            }
        } else {
            Log.e(TAG, "Unexpected credential type: ${credential.type}")
            onError("Tipe kredensial tidak didukung (${credential.type}).\nSHA-1 APK: $sha1")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "GetCredentialCancellationException: ${e.message}", e)
        onError(
            "Dibatalkan / ditolak Google (${e.message ?: "tanpa detail"}).\n" +
                "SHA-1 APK: $sha1"
        )
    } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google credential available", e)
        onError(
            "Akun Google tidak ditemukan (${e.message ?: "NoCredential"}).\n" +
                "SHA-1 APK: $sha1"
        )
    } catch (e: GoogleIdTokenParsingException) {
        Log.e(TAG, "Invalid Google ID token", e)
        onError(
            "Token akun Google tidak valid (${e.message ?: "parse error"}).\n" +
                "SHA-1 APK: $sha1"
        )
    } catch (e: GetCredentialException) {
        Log.e(TAG, "CredentialManager error: ${e.type} - ${e.message}", e)
        onError(
            "${e.type}: ${e.message ?: "Google Sign-In gagal"}.\n" +
                "SHA-1 APK: $sha1"
        )
    } catch (e: FirebaseAuthException) {
        Log.e(TAG, "FirebaseAuth error: ${e.errorCode} - ${e.message}", e)
        onError(
            "[${e.errorCode}] ${e.message ?: "Autentikasi Firebase gagal"}.\n" +
                "SHA-1 APK: $sha1"
        )
    } catch (e: Exception) {
        Log.e(TAG, "Firebase Google sign-in error", e)
        onError(
            "${e.javaClass.simpleName}: ${e.message ?: "Google Sign-In gagal"}.\n" +
                "SHA-1 APK: $sha1"
        )
    } finally {
        onStatusChange("")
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
