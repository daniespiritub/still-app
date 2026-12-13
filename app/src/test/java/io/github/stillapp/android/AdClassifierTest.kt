// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import io.github.stillapp.android.AdClassifier.Reason
import io.github.stillapp.android.AdClassifier.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdClassifierTest {
    private fun track(id: String? = null, title: String? = null, flag: Long = 0) =
        Track(mediaId = id, title = title, artist = null, adFlag = flag, durationMs = 30_000)

    @Test fun flagWins() = assertEquals(Reason.FLAG, AdClassifier.reason(track("spotify:track:1", "Song", flag = 1)))

    @Test fun adMediaId() = assertEquals(Reason.MEDIA_ID, AdClassifier.reason(track("spotify:ad:abc", "Anything")))

    // Seen on a Samsung S21 with Spotify 9.2.6 (Spanish UI): title "Anuncio", subtitle "1 de 1".
    @Test fun localizedTitle() = assertEquals(Reason.TITLE, AdClassifier.reason(track(null, "Anuncio")))

    @Test fun titleTrimAndCase() = assertTrue(AdClassifier.isAd(track("", "  ADVERTISEMENT ")))

    @Test fun songNamedAdvertisementIsMusic() = assertNull(AdClassifier.reason(track("spotify:track:42", "Advertisement")))

    @Test fun episodeIsNeverAnAdByTitle() = assertFalse(AdClassifier.isAd(track("spotify:episode:7", "Pubblicità")))

    @Test fun normalSong() = assertFalse(AdClassifier.isAd(track("spotify:track:9", "Bachateo")))

    @Test fun nothingKnown() = assertFalse(AdClassifier.isAd(track(null, null)))
}
