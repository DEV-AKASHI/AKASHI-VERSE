package com.akashiverse.core.model

/** Identidad y estado de un proveedor. */
data class ProviderInfo(
    val id: String,
    val name: String,
    val capabilities: ProviderCapabilities = ProviderCapabilities(),
    val isEnabled: Boolean = true,
)
