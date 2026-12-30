package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.widget.Toast
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private suspend fun showErrorToast(context: Context, message: String) {
    withContext(Dispatchers.Main) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
}

object AdminConfig {
    val ADMIN_UIDS = setOf(
        "7aFXbgvVxbXXusy6vRWcnl1otSa2",
        "VWxKPykS4jQfQvgYxhnxy9n8ciu1"
    )
    val ADMIN_EMAILS = setOf(
        "arias.francisco.cv@gmail.com",
        "aenriquezcampod@gmail.com"
    )

    fun isAdmin(uid: String?, email: String?, isEmailVerified: Boolean): Boolean {
        if (uid != null && uid in ADMIN_UIDS) return true
        return isEmailVerified && email != null && email in ADMIN_EMAILS
    }
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim().also {
            require(it.isNotEmpty()) { "default_web_client_id está vacío" }
        }
    } catch (e: Exception) {
        val msg = "${e.javaClass.simpleName}: ${e.message}"
        Log.e("Auth", "autoSignIn clientId error: $msg", e)
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                try {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseAuthException) {
                    val msg = "${e.javaClass.simpleName} (${e.errorCode}): ${e.message}"
                    Log.e("Auth", "autoSignIn signInWithCredential failed: $msg", e)
                    showErrorToast(context, msg)
                    onUnauthenticated()
                } catch (e: Exception) {
                    val msg = "${e.javaClass.simpleName}: ${e.message}"
                    Log.e("Auth", "autoSignIn signInWithCredential failed: $msg", e)
                    showErrorToast(context, msg)
                    onUnauthenticated()
                }
            } else {
                val msg = "Tipo de credencial inesperado: ${cred.type}"
                Log.w("Auth", msg)
                showErrorToast(context, msg)
                onUnauthenticated()
            }
        } catch (_: NoCredentialException) {
            onUnauthenticated()
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "autoSignIn cancelled (${e.type}): ${e.errorMessage ?: e.message}", e)
            onUnauthenticated()
        } catch (e: GetCredentialException) {
            val msg = "${e.javaClass.simpleName} (${e.type}): ${e.errorMessage ?: e.message}"
            Log.e("Auth", "autoSignIn CredentialManager error: $msg", e)
            showErrorToast(context, msg)
            onUnauthenticated()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = "${e.javaClass.simpleName}: ${e.message}"
            Log.e("Auth", "autoSignIn failed: $msg", e)
            showErrorToast(context, msg)
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val activity = context.findActivity() ?: run {
        val msg = "IllegalStateException: No se pudo iniciar Google Sign-In sin una Activity válida."
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        onAuthError(msg)
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim().also {
            require(it.isNotEmpty()) { "default_web_client_id está vacío" }
        }
    } catch (e: Exception) {
        val msg = "${e.javaClass.simpleName}: ${e.message}"
        Log.e("Auth", "clientId error: $msg", e)
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        onAuthError(msg)
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                try {
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseAuthException) {
                    val msg = "${e.javaClass.simpleName} (${e.errorCode}): ${e.message}"
                    Log.e("Auth", "FirebaseAuth signInWithCredential error: $msg", e)
                    showErrorToast(context, msg)
                    onAuthError(msg)
                } catch (e: Exception) {
                    val msg = "${e.javaClass.simpleName}: ${e.message}"
                    Log.e("Auth", "signInWithCredential error: $msg", e)
                    showErrorToast(context, msg)
                    onAuthError(msg)
                }
            } else {
                val msg = "Tipo de credencial inesperado: ${cred.type}"
                Log.e("Auth", msg)
                showErrorToast(context, msg)
                onAuthError(msg)
            }
        } catch (e: GetCredentialCancellationException) {
            val msg = "${e.javaClass.simpleName} (${e.type}): ${e.errorMessage ?: e.message}"
            Log.w("Auth", "Google Sign-In cancelled/dismissed: $msg", e)
            showErrorToast(context, msg)
            onAuthError(msg)
        } catch (e: GetCredentialException) {
            val msg = "${e.javaClass.simpleName} (${e.type}): ${e.errorMessage ?: e.message}"
            Log.e("Auth", "Credential Manager error: $msg", e)
            showErrorToast(context, msg)
            onAuthError(msg)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = "${e.javaClass.simpleName}: ${e.message}"
            Log.e("Auth", "Google Sign-In failed: $msg", e)
            showErrorToast(context, msg)
            onAuthError(msg)
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
