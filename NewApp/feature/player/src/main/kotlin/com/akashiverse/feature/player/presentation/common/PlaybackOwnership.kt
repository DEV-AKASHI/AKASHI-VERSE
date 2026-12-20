package com.akashiverse.feature.player.presentation.common

import com.akashiverse.core.model.StreamSource

/** Old back-stack ViewModels must never save or stop a newer session on the shared player. */
internal fun ownsPlaybackSource(expected: StreamSource?, actual: StreamSource?): Boolean =
    expected != null && actual != null && expected.url == actual.url && expected.headers == actual.headers
