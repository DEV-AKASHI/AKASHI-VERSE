package com.akashiverse.core.model

data class ViewerProfile(val id: String, val name: String, val avatarId: String = "orbit") {
    companion object {
        const val DEFAULT_ID = "principal"
        const val MAX_PROFILES = 5
        val Default = ViewerProfile(DEFAULT_ID, "Principal")

        fun cleanName(value: String): String = value.trim().replace(Regex("\\s+"), " ")
            .filterNot(Char::isISOControl).take(24)
    }
}

enum class ProfileAvatar(val id: String, val label: String) {
    ORBIT("orbit", "Órbita"), FOX("fox", "Zorro solar"), OWL("owl", "Búho lunar"),
    ROBOT("robot", "Pixel"), CAT("cat", "Gato cósmico"), GHOST("ghost", "Nube"),
    MANTA("manta", "Manta estelar"), BEAR("bear", "Oso polar");
    companion object {
        fun safeId(raw: String?): String = entries.firstOrNull { it.id == raw }?.id ?: ORBIT.id
    }
}

/** Storage-only namespace; public IDs and existing Principal records stay unchanged. */
object ProfileLibraryKey {
    private const val PREFIX = "__haven_profile__/"
    fun encode(profileId: String, mediaId: String): String =
        if (profileId == ViewerProfile.DEFAULT_ID) mediaId else "$PREFIX$profileId/$mediaId"
    fun decode(profileId: String, stored: String): String? =
        if (profileId == ViewerProfile.DEFAULT_ID) stored.takeUnless { it.startsWith(PREFIX) }
        else stored.takeIf { it.startsWith("$PREFIX$profileId/") }?.removePrefix("$PREFIX$profileId/")
}
