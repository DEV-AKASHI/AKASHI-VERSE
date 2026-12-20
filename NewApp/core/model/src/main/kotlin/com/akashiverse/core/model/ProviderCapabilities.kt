package com.akashiverse.core.model

/** Operaciones que un proveedor puede realizar. */
data class ProviderCapabilities(
    val supportsCatalog: Boolean = false,
    val supportsSearch: Boolean = false,
    val supportsDetail: Boolean = false,
    val supportsStreams: Boolean = false,
    val supportsLive: Boolean = false,
)
