package com.droiddeck.launcher.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FexDiskCacheTest {
    @Test fun everyPresetButStabilityKeepsTranslatedCodeOnDisk() {
        FexPreset.all.forEach { preset ->
            val expected = if (preset.id == "STABILITY") "0" else "1"
            assertEquals(preset.id, expected, GameEnvironment.defaults(preset.id)["FEX_DISKCACHE"])
        }
    }
}
