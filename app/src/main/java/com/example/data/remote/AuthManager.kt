package com.example.data.remote

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.data.local.PreferencesManager
import com.example.security.AuthTokenHolder
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class AuthFlowResult {
    data class Success(val email: String, val name: String?) : AuthFlowResult()
    data class NeedsDriveConsent(val pendingIntent: PendingIntent) : AuthFlowResult()
    data object Cancelled : AuthFlowResult()
    data class Error(val message: String, val isConfigMissing: Boolean = false) : AuthFlowResult()
}

private data class PendingGoogleUser(
    val email: String,
    val name: String?,
    val photoUrl: String?
)

@Singleton
class AuthManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val preferencesManager: PreferencesManager,
    private val authTokenHolder: AuthTokenHolder
) {
    companion object {
        const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
        private const val PLACEHOLDER_CLIENT_ID = "YOUR_GOOGLE_WEB_CLIENT_ID.apps.googleusercontent.com"
    }

    @Volatile
    private var pendingUser: PendingGoogleUser? = null

    private fun getWebClientId(): String =
        appContext.getString(R.string.google_web_client_id).trim()

    fun isClientIdConfigured(): Boolean {
        val id = getWebClientId()
        return id.isNotEmpty() && id != PLACEHOLDER_CLIENT_ID
    }

    suspend fun signInWithGoogle(activity: FragmentActivity): AuthFlowResult {
        val webClientId = getWebClientId()
        if (webClientId.isEmpty() || webClientId == PLACEHOLDER_CLIENT_ID) {
            return AuthFlowResult.Error(
                message = "Web Client ID Google belum dikonfigurasi.",
                isConfigMissing = true
            )
        }

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(
            serverClientId = webClientId
        )
            .setNonce(generateSecureNonce())
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val wrappedContext = MutableContextWrapper(activity)
            val result = credentialManager.getCredential(
                context = wrappedContext,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleId = GoogleIdTokenCredential.createFrom(credential.data)
                pendingUser = PendingGoogleUser(
                    email = googleId.id,
                    name = googleId.displayName,
                    photoUrl = googleId.profilePictureUri?.toString()
                )
                requestDriveAuthorization(activity, googleId.id, googleId.displayName)
            } else {
                AuthFlowResult.Error("Jenis kredensial Google tidak dikenali.")
            }
        } catch (_: GetCredentialCancellationException) {
            pendingUser = null
            AuthFlowResult.Cancelled
        } catch (_: NoCredentialException) {
            pendingUser = null
            AuthFlowResult.Error("Tidak ada akun Google yang tersedia di perangkat ini.")
        } catch (e: GetCredentialException) {
            pendingUser = null
            AuthFlowResult.Error("Gagal masuk dengan Google: ${e.localizedMessage ?: "Terjadi kesalahan"}")
        } catch (e: Exception) {
            pendingUser = null
            AuthFlowResult.Error("Terjadi gangguan saat autentikasi: ${e.localizedMessage ?: "Coba lagi"}")
        }
    }

    suspend fun requestDriveAuthorization(
        activity: FragmentActivity,
        email: String = "",
        name: String? = null
    ): AuthFlowResult {
        return try {
            val requestBuilder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            if (email.isNotBlank()) {
                requestBuilder.setAccount(Account(email, "com.google"))
            }

            val result = Identity.getAuthorizationClient(activity)
                .authorize(requestBuilder.build())
                .awaitTask()

            if (result.hasResolution()) {
                val pendingIntent = result.pendingIntent
                if (pendingIntent != null) {
                    AuthFlowResult.NeedsDriveConsent(pendingIntent)
                } else {
                    pendingUser = null
                    AuthFlowResult.Error("Izin akses Google Drive tidak dapat ditampilkan.")
                }
            } else {
                val token = result.accessToken
                if (!token.isNullOrBlank()) {
                    authTokenHolder.setToken(token)
                    commitPendingUserIfPresent()
                    AuthFlowResult.Success(email, name)
                } else {
                    pendingUser = null
                    AuthFlowResult.Error("Token akses Google Drive kosong. Silakan coba lagi.")
                }
            }
        } catch (e: Exception) {
            pendingUser = null
            AuthFlowResult.Error("Gagal meminta izin Google Drive: ${e.localizedMessage ?: "Coba lagi"}")
        }
    }

    suspend fun reauthorizeDrive(activity: FragmentActivity): AuthFlowResult {
        val prefs = preferencesManager.preferencesFlow.first()
        val email = prefs.userEmail.orEmpty()
        return requestDriveAuthorization(activity, email, prefs.userName)
    }

    suspend fun handleDriveConsentResult(context: Context, data: Intent?): Boolean {
        val token = runCatching {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            authResult.accessToken
        }.getOrNull()

        return if (!token.isNullOrBlank()) {
            authTokenHolder.setToken(token)
            commitPendingUserIfPresent()
            true
        } else {
            pendingUser = null
            false
        }
    }

    private suspend fun commitPendingUserIfPresent() {
        val user = pendingUser ?: return
        preferencesManager.saveSignedInUser(
            email = user.email,
            name = user.name,
            photoUrl = user.photoUrl
        )
        pendingUser = null
    }

    suspend fun refreshDriveTokenSilently(): String? {
        val current = authTokenHolder.getTokenOrNull()
        if (!current.isNullOrBlank()) return current

        return runCatching {
            val email = preferencesManager.preferencesFlow.first().userEmail.orEmpty()
            val requestBuilder = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            if (email.isNotBlank()) {
                requestBuilder.setAccount(Account(email, "com.google"))
            }
            val result = Identity.getAuthorizationClient(appContext)
                .authorize(requestBuilder.build())
                .awaitTask()
            if (!result.hasResolution() && !result.accessToken.isNullOrBlank()) {
                authTokenHolder.setToken(result.accessToken)
                result.accessToken
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun signOut() {
        pendingUser = null
        authTokenHolder.clear()
        runCatching {
            CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
        }
        preferencesManager.signOut()
    }

    private fun generateSecureNonce(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> cont.resume(result) }
        addOnFailureListener { exception -> cont.resumeWithException(exception) }
        addOnCanceledListener { cont.cancel() }
    }
}
