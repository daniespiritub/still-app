// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 danivex. Additional terms (GPL-3.0 section 7): see ADDITIONAL_TERMS.md

package io.github.stillapp.android

import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test fun newerVersionsCompareHigher() {
        assertTrue(Updater.compare("0.4.1", "0.4.0") > 0)
        assertTrue(Updater.compare("0.10.0", "0.9.3") > 0)
        assertTrue(Updater.compare("1.0.0", "0.99.99") > 0)
    }

    @Test fun sameOrOlderIsNotAnUpdate() {
        assertTrue(Updater.compare("0.4.0", "0.4.0") == 0)
        assertTrue(Updater.compare("0.4", "0.4.0") == 0)
        assertTrue(Updater.compare("0.3.9", "0.4.0") < 0)
    }
}
