package com.akashiverse.core.model

data class HavenAccountUser(val id: String, val email: String, val username: String? = null)
data class GoogleSignInChallenge(val id: String, val nonce: String, val webClientId: String)
data class AccountDevice(val id: String, val name: String, val createdAt: Long, val current: Boolean)
data class AccountDeviceLink(val code: String, val qrPayload: String, val expiresAt: Long)
data class DeviceLinkPreview(val code: String, val name: String, val expiresAt: Long)
data class HavenAccountState(
    val initializing: Boolean = true,
    val configured: Boolean? = null,
    val passwordAuthEnabled: Boolean = false,
    val googleAuthEnabled: Boolean = false,
    val user: HavenAccountUser? = null,
    val needsSignIn: Boolean = false,
    val message: String? = null,
    val devices: List<AccountDevice> = emptyList(),
    val link: AccountDeviceLink? = null,
    val preview: DeviceLinkPreview? = null,
    val lastSyncedAt: Long? = null,
)

/** QR contents identify only a pending request; they are never login credentials. */
object HavenDeviceCode {
    private val CODE_PATTERN = Regex("[ABCDEFGHJKMNPQRSTVWXYZ23456789]{8}")

    fun parse(raw: String): String? {
        val cleaned = raw.trim().uppercase()
            .removePrefix("HAVEN:LINK:")
            .replace(" ", "")
            .replace("-", "")
        return cleaned.takeIf { CODE_PATTERN.matches(it) }
    }
}
