package com.akashiverse.providers.api

/** Categorías de error normalizadas entre proveedores. */
enum class ProviderErrorCode {
    NETWORK,
    NOT_FOUND,
    RATE_LIMITED,
    INVALID_RESPONSE,
    UNSUPPORTED,
    UNKNOWN,
}

/** Error de proveedor con código estable para la UI y el registro. */
class ProviderException(
    message: String,
    val code: ProviderErrorCode = ProviderErrorCode.UNKNOWN,
    cause: Throwable? = null,
) : Exception(message, cause)
