package com.akashiverse.mobile

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.akashiverse.core.model.GoogleSignInChallenge
import com.akashiverse.core.model.HavenDeviceCode
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Native Google account sheet and native scanner; neither flow opens a web page. */
internal class NativeIdentity(private val activity: Activity) {
    suspend fun signIn(challenge: GoogleSignInChallenge): String {
        val nonce = MessageDigest.getInstance("SHA-256").digest(challenge.nonce.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val option = GetGoogleIdOption.Builder().setServerClientId(challenge.webClientId)
            .setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).setNonce(nonce).build()
        val response = try {
            CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        } catch (cancelled: GetCredentialCancellationException) { throw CancellationException("Acceso cancelado", cancelled) }
        catch (_: GetCredentialException) {
            throw IllegalStateException("Google no está disponible ahora. Comprueba los servicios de Google o vincula este dispositivo desde otro móvil")
        }
        val credential = response.credential
        require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "No se pudo verificar la cuenta de Google"
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
    suspend fun scan(): String = suspendCancellableCoroutine { continuation ->
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom().build()
        GmsBarcodeScanning.getClient(activity, options).startScan()
            .addOnSuccessListener { result ->
                if (continuation.isActive) {
                    val code = result.rawValue?.let(HavenDeviceCode::parse)
                    if (code != null) continuation.resume(code)
                    else continuation.resumeWithException(IllegalArgumentException("Este QR no es un código de vinculación de HAVEN"))
                }
            }
            .addOnCanceledListener { if (continuation.isActive) continuation.cancel() }
            .addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(
                IllegalStateException("No se pudo abrir el escáner. Puedes introducir el código manualmente")) }
    }
}
