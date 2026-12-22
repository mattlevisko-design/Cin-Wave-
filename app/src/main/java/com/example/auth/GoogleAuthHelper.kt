package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import java.security.MessageDigest
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
): Job {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return Job().apply { complete() }
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return Job().apply { complete() }
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return Job().apply { complete() }
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return Job().apply { complete() }
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("Auth", "Silent auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

private const val REGISTERED_DEBUG_SHA1 = "C7:31:44:E6:E6:2C:72:8B:4F:31:10:B2:9E:68:E2:76:5E:AF:F8:61"

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    forceAccountPicker: Boolean = false,
    previousJob: Job? = null,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
): Job? {
    val activity = context.findActivity() ?: run {
        onAuthError("Impossible de lancer la connexion Google sans contexte d'activité.")
        return null
    }
    if (activity.isFinishing || activity.isDestroyed) {
        onAuthError("Impossible de lancer la connexion Google : l'écran est en cours de fermeture.")
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configuration Google Sign-In manquante (identifiant client introuvable).")
        return null
    }
    if (clientId.isBlank()) {
        onAuthError("Identifiant client Google vide. Vérifiez la configuration Firebase.")
        return null
    }

    // One credential option per GetCredentialRequest keeps Android 16 (API 36) bottom sheet responsive.
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId = clientId).build())
        .build()

    return scope.launch {
        try {
            previousJob?.cancelAndJoin()
            if (forceAccountPicker) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("Auth", "Could not clear cached credential state before picker: ${e.message}")
                }
            }
            val result = try {
                credentialManager.getCredential(activity, primaryRequest)
            } catch (primaryError: NoCredentialException) {
                Log.w("Auth", "Primary Google Sign-In returned NoCredentialException; retrying with GetGoogleIdOption", primaryError)
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activity, fallbackRequest)
            }

            val cred = result.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError("Type d'identifiant Google inattendu. Veuillez réessayer.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            val msg = e.message.orEmpty()
            val sha1 = getAppSigningSha1(activity)
            val shaSuffix = if (sha1 != null) "\nSHA-1 de cet APK : $sha1" else ""
            val looksLikeConfigError = msg.contains("developer", ignoreCase = true) ||
                msg.contains("28444") ||
                msg.contains("28436") ||
                msg.contains("10:") ||
                msg.contains("sha", ignoreCase = true)
            val hasMismatchedSha1 = sha1 != null && !sha1.equals(REGISTERED_DEBUG_SHA1, ignoreCase = true)
            val detail = msg.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            when {
                looksLikeConfigError -> {
                    onAuthError(
                        "Erreur de configuration Google Sign-In (certificat SHA / OAuth non reconnu)$detail.$shaSuffix"
                    )
                }
                hasMismatchedSha1 -> {
                    onAuthError(
                        "Connexion Google refusée ou annulée$detail : la signature SHA-1 de cet APK ($sha1) ne correspond pas à la clé enregistrée dans Firebase ($REGISTERED_DEBUG_SHA1)."
                    )
                }
                else -> {
                    onAuthError(
                        "Connexion Google annulée ou refusée$detail. Vérifiez votre compte Google, les services Google Play et l'empreinte enregistrée dans Firebase.$shaSuffix"
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google account available: ${e.message}", e)
            onAuthError("Aucun compte Google disponible sur cet appareil. Ajoutez un compte Google dans les paramètres Android puis réessayez.")
        } catch (e: GetCredentialUnsupportedException) {
            Log.e("Auth", "Credential Manager unsupported", e)
            onAuthError("La connexion Google n'est pas prise en charge sur cet appareil (services Google Play requis).")
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e("Auth", "Credential provider configuration error", e)
            onAuthError("Services Google Play introuvables ou obsolètes. Mettez-les à jour puis réessayez.")
        } catch (e: FirebaseNetworkException) {
            Log.e("Auth", "Network error during Google Sign-In", e)
            onAuthError("Connexion internet indisponible. Vérifiez votre réseau et réessayez.")
        } catch (e: FirebaseAuthException) {
            Log.e("Auth", "Firebase Auth error (${e.errorCode}): ${e.message}", e)
            onAuthError(mapFirebaseAuthErrorFr(e))
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Credential error (${e.type}): ${e.message}", e)
            onAuthError(mapCredentialErrorFr(e, getAppSigningSha1(activity)))
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError("Échec de la connexion Google : ${e.localizedMessage ?: "erreur inconnue."}")
        }
    }
}

@Suppress("DEPRECATION")
private fun getAppSigningSha1(context: Context): String? = runCatching {
    val pm = context.packageManager
    val pkg = context.packageName
    val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val info = pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES)
        val signingInfo = info.signingInfo ?: return null
        val signatures = if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
        signatures?.firstOrNull()?.toByteArray()
    } else {
        pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures?.firstOrNull()?.toByteArray()
    } ?: return null
    val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
    digest.joinToString(":") { "%02X".format(it) }
}.getOrNull()

private fun mapFirebaseAuthErrorFr(e: FirebaseAuthException): String = when (e.errorCode) {
    "ERROR_OPERATION_NOT_ALLOWED" ->
        "La connexion Google n'est pas activée sur le projet Firebase."
    "ERROR_USER_DISABLED" ->
        "Ce compte Google a été désactivé."
    "ERROR_INVALID_CREDENTIAL", "ERROR_INVALID_CUSTOM_TOKEN" ->
        "Jeton Google invalide ou expiré. Veuillez réessayer."
    "ERROR_NETWORK_REQUEST_FAILED" ->
        "Impossible de joindre Firebase. Vérifiez votre connexion internet."
    else ->
        "Échec d'authentification Firebase (${e.errorCode})."
}

private fun mapCredentialErrorFr(e: GetCredentialException, sha1: String?): String {
    val msg = e.message.orEmpty()
    val shaSuffix = if (sha1 != null) " SHA-1 de cet APK : $sha1" else ""
    return when {
        msg.contains("28444") || msg.contains("28436") || msg.contains("developer", ignoreCase = true) || msg.contains("10:") ->
            "Configuration OAuth Google invalide pour cet APK (empreinte SHA-1/SHA-256 ou package non associé).$shaSuffix"
        msg.contains("16:") || msg.contains("reauth", ignoreCase = true) ->
            "La session Google a besoin d'être reconnectée dans les paramètres de l'appareil."
        msg.contains("network", ignoreCase = true) ->
            "Erreur réseau lors de la connexion Google. Vérifiez votre connexion."
        else ->
            "Impossible de se connecter avec Google (${e.localizedMessage ?: e.type})."
    }
}

fun openAddGoogleAccount(
    context: Context,
    onError: (String) -> Unit
) {
    val addAccountIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
        putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val openedSettings = runCatching {
        context.startActivity(addAccountIntent)
    }.isSuccess
    if (!openedSettings) {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://accounts.google.com/signup")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openedBrowser = runCatching {
            context.startActivity(browserIntent)
        }.isSuccess
        if (!openedBrowser) {
            onError("Impossible d'ouvrir les paramètres ou le navigateur pour créer un compte Google.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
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
