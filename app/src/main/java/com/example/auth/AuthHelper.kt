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
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    val idTokenListener = FirebaseAuth.IdTokenListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(authListener)
    addIdTokenListener(idTokenListener)
    awaitClose {
        removeAuthStateListener(authListener)
        removeIdTokenListener(idTokenListener)
    }
}

private fun safeCurrentUser(): FirebaseUser? = runCatching { Firebase.auth.currentUser }.getOrNull()

/**
 * Silent auto sign-in for returning authorized Google accounts using a single
 * GetGoogleIdOption per GetCredentialRequest.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    safeCurrentUser()?.let { existing ->
        onAuthSuccess(existing)
        return
    }
    if (credentialManager == null) {
        Log.w("Auth", "CredentialManager unavailable during auto sign-in")
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (t: Throwable) {
        Log.w("Auth", "default_web_client_id missing during auto sign-in", t)
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        Log.w("Auth", "default_web_client_id blank during auto sign-in")
        onUnauthenticated()
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        Log.w("Auth", "No Activity context available for auto sign-in")
        onUnauthenticated()
        return
    }

    val request = try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
    } catch (t: Throwable) {
        Log.w("Auth", "Failed to build silent Google ID request: ${t.message}", t)
        onUnauthenticated()
        return
    }

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val signedInUser = withContext(NonCancellable) {
                    val result = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                        .await()
                    result.user ?: safeCurrentUser()
                }
                withContext(Dispatchers.Main.immediate) {
                    if (signedInUser != null) {
                        onAuthSuccess(signedInUser)
                    } else {
                        onUnauthenticated()
                    }
                }
            } else {
                withContext(Dispatchers.Main.immediate) { onUnauthenticated() }
            }
        } catch (e: CancellationException) {
            val activeUser = safeCurrentUser()
            if (activeUser != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    onAuthSuccess(activeUser)
                }
            }
            throw e
        } catch (e: NoCredentialException) {
            Log.d("Auth", "No authorized Google credential for silent sign-in: ${e.message}")
            withContext(Dispatchers.Main.immediate) { onUnauthenticated() }
        } catch (t: Throwable) {
            Log.w("Auth", "Silent auto sign-in skipped: ${t.message}", t)
            val activeUser = safeCurrentUser()
            withContext(Dispatchers.Main.immediate) {
                if (activeUser != null) {
                    onAuthSuccess(activeUser)
                } else {
                    onUnauthenticated()
                }
            }
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption exclusively (one option per request
 * for Android API 36 bottom-sheet responsiveness).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: (String?) -> Unit = {}
) {
    safeCurrentUser()?.let { existing ->
        onAuthSuccess(existing)
        return
    }
    if (credentialManager == null) {
        onAuthError("Google Sign-In is unavailable on this device (Credential Manager initialization failed).")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (t: Throwable) {
        Log.e("Auth", "Missing default_web_client_id", t)
        onAuthError("Google Sign-In config error: default_web_client_id missing (${t.localizedMessage ?: "check google-services.json"}).")
        return
    }
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In config error: default_web_client_id is empty.")
        return
    }
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In: host Activity unavailable.")
        return
    }

    val request = try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
    } catch (t: Throwable) {
        Log.e("Auth", "Failed to build Google Sign-In request", t)
        onAuthError("Google Sign-In setup error (${t.javaClass.simpleName}): ${t.localizedMessage ?: "invalid client ID"}")
        return
    }

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (idToken.isBlank()) {
                    withContext(Dispatchers.Main.immediate) {
                        onAuthError("Google Sign-In returned an empty ID token. Please try again.")
                    }
                    return@launch
                }
                val signedInUser = withContext(NonCancellable) {
                    val result = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                        .await()
                    result.user ?: safeCurrentUser()
                }
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    if (signedInUser != null) {
                        Log.i("Auth", "Google Sign-In succeeded for uid=${signedInUser.uid}")
                        onAuthSuccess(signedInUser)
                    } else {
                        onAuthError("Signed in with Google, but FirebaseAuth returned a null user. Please try again.")
                    }
                }
            } else {
                withContext(Dispatchers.Main.immediate) {
                    onAuthError("Unexpected credential type (${cred.type}) returned by Google Sign-In.")
                }
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val activeUser = safeCurrentUser()
            withContext(Dispatchers.Main.immediate) {
                if (activeUser != null) {
                    onAuthSuccess(activeUser)
                } else {
                    onAuthCancelled(e.localizedMessage)
                }
            }
        } catch (e: CancellationException) {
            val activeUser = safeCurrentUser()
            if (activeUser != null) {
                withContext(NonCancellable + Dispatchers.Main.immediate) {
                    onAuthSuccess(activeUser)
                }
            }
            throw e
        } catch (t: Throwable) {
            Log.e("Auth", "Google Sign-In failed", t)
            val activeUser = safeCurrentUser()
            val detail = t.localizedMessage?.takeIf { it.isNotBlank() } ?: t.toString()
            val exactMessage = "Google Sign-In failed (${t.javaClass.simpleName}): $detail"
            withContext(Dispatchers.Main.immediate) {
                if (activeUser != null) {
                    onAuthSuccess(activeUser)
                } else {
                    onAuthError(exactMessage)
                }
            }
        }
    }
}

/**
 * Clean sign-out inside NonCancellable so Credential Manager cleanup completes
 * before Firebase signOut even when the UI unmounts.
 */
fun signOutUser(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (t: Throwable) {
                Log.w("Auth", "Failed to clear credential state: ${t.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                    .onFailure { Log.w("Auth", "Firebase signOut warning: ${it.message}") }
                withContext(Dispatchers.Main.immediate) {
                    onSignOutComplete()
                }
            }
        }
    }
}
