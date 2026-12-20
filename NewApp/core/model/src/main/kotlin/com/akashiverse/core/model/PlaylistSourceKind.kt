package com.akashiverse.core.model

/** Origen de una lista IPTV. Nunca contiene credenciales. */
enum class PlaylistSourceKind {
    REMOTE_URL,
    LOCAL_FILE,
    RAW_TEXT,
}
