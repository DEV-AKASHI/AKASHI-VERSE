package com.akashiverse.feature.favorites.presentation.common

import com.akashiverse.core.model.Favorite
import com.akashiverse.core.model.FavoriteKind
import com.akashiverse.core.model.MediaType

internal fun Favorite.libraryType(): MediaType? = when {
    kind == FavoriteKind.CHANNEL -> MediaType.LIVE
    Regex("(^|:)movie(:|$)", RegexOption.IGNORE_CASE).containsMatchIn(id) -> MediaType.MOVIE
    Regex("(^|:)series(:|$)", RegexOption.IGNORE_CASE).containsMatchIn(id) -> MediaType.SERIES
    Regex("(^|:)anime(:|$)", RegexOption.IGNORE_CASE).containsMatchIn(id) -> MediaType.ANIME
    else -> null
}
