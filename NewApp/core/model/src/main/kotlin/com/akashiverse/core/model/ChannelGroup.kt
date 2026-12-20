package com.akashiverse.core.model

/** Categoría de la parrilla de TV en vivo. */
data class ChannelGroup(
    val id: String,
    val name: String,
    val channels: List<Channel> = emptyList(),
)
