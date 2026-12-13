// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

/**
 * Decides whether what Spotify is playing is an ad, from the metadata Spotify
 * publishes in its media session (the same data the lock screen shows).
 *
 * Spotify marks an ad in up to three ways, from most to least reliable:
 * the `android.media.metadata.ADVERTISEMENT` flag, a `spotify:ad:` media ID,
 * and a localized title such as "Advertisement" / "Anuncio". The title is only
 * trusted when the media ID does not say it is a track or an episode, so a song
 * literally called "Advertisement" is never skipped.
 */
object AdClassifier {
    const val KEY_ADVERTISEMENT = "android.media.metadata.ADVERTISEMENT"

    enum class Reason { FLAG, MEDIA_ID, TITLE }

    data class Track(
        val mediaId: String?,
        val title: String?,
        val artist: String?,
        val adFlag: Long,
        val durationMs: Long,
    )

    private val AD_TITLES = setOf(
        "advertisement", "ad", "anuncio", "publicidad", "pubblicità", "pubblicita",
        "annuncio", "annuncio pubblicitario", "publicité", "publicite", "annonce",
        "werbung", "anzeige", "publicidade", "anúncio", "anuncio publicitario",
        "reklama", "reclame", "advertentie", "mainos", "reklam", "spotify ad",
    )

    fun reason(t: Track): Reason? {
        if (t.adFlag == 1L) return Reason.FLAG
        val id = t.mediaId.orEmpty()
        if (id.startsWith("spotify:ad:")) return Reason.MEDIA_ID
        if (id.startsWith("spotify:track:") || id.startsWith("spotify:episode:") ||
            id.startsWith("spotify:local:")
        ) return null
        val title = t.title?.trim()?.lowercase() ?: return null
        return if (title in AD_TITLES) Reason.TITLE else null
    }

    fun isAd(t: Track): Boolean = reason(t) != null
}
