package com.kartikey.ares.data

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Thrown with a message that can be shown to the user as is. */
class SignInException(message: String, cause: Throwable? = null) : Exception(message, cause)

class AuthRepository(private val auth: FirebaseAuth) {

    val user: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /**
     * Shows Google's account picker, then signs in to Firebase with the chosen account.
     * Returns false if the person closed the picker.
     */
    suspend fun signInWithGoogle(activity: Activity): Boolean {
        val clientId = webClientId(activity)
            ?: throw SignInException("This build has no Google sign-in setup. Add google-services.json and rebuild.")
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()

        val credential = try {
            CredentialManager.create(activity).getCredential(activity, request).credential
        } catch (e: GetCredentialCancellationException) {
            return false
        } catch (e: NoCredentialException) {
            throw SignInException("No Google account found on this phone. Add one in Settings, then try again.", e)
        } catch (e: GetCredentialException) {
            throw SignInException("Google sign-in failed: ${e.message ?: e.type}", e)
        }

        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw SignInException("Google sign-in returned an unexpected credential.")
        }
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        try {
            auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        } catch (e: Exception) {
            throw SignInException("Couldn't sign in to Firebase: ${e.message}", e)
        }
        return true
    }

    /** A fresh Firebase ID token for the signed-in person, proving who they are to the Ares server. */
    suspend fun idToken(): String? = auth.currentUser?.getIdToken(false)?.await()?.token

    suspend fun signOut(context: Context) {
        auth.signOut()
        // Forget the chosen account so the picker shows again next time.
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }

    /**
     * The OAuth web client ID that the google-services plugin generates from
     * google-services.json. Looked up by name so the app still builds without that file.
     */
    @SuppressLint("DiscouragedApi")
    private fun webClientId(context: Context): String? {
        val id = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        return if (id == 0) null else context.getString(id)
    }
}
