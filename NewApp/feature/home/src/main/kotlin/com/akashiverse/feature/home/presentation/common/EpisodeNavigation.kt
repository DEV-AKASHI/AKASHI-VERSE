package com.akashiverse.feature.home.presentation.common

import com.akashiverse.core.model.MediaItem

/** Keeps the selected release's episode id separate from its parent show's id. */
internal fun MediaItem.openFromHomeSection(
    sectionKey: HomeSectionKey,
    onOpenMedia: (String) -> Unit,
    onPlayEpisode: (mediaId: String, episodeId: String, title: String) -> Unit,
) {
    if (sectionKey.isEpisodeSection && episodeReleaseLabel != null) {
        onPlayEpisode(releaseMediaId, id, title)
    } else {
        onOpenMedia(id)
    }
}
