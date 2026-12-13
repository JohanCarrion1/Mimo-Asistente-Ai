package com.kai.app.voice

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeLanguagesTest {
    @Test fun prioritizesTheRegionOfTheDeviceAndRemembersAWorkingVariant() {
        val device = Locale.forLanguageTag("es-PE")
        val options = WakeLanguages.candidates(device, lastWorking = "es_US")
        assertEquals(listOf("es-US", "es-PE", "es-MX"), options.take(3))
        assertEquals(options.distinct(), options)
    }

    @Test fun usesSpanishEvenWhenThePhoneInterfaceUsesAnotherLanguage() {
        val options = WakeLanguages.candidates(Locale.JAPAN, lastWorking = null)
        assertTrue(options.all { Locale.forLanguageTag(it).language == "es" })
        assertTrue("es-419" in options)
        assertTrue("es" in options)
    }

    @Test fun canSelectTheOnlyInstalledSpanishModelEvenWhenItIsNotTheDefault() {
        val preferred = WakeLanguages.candidates(Locale.forLanguageTag("es-PE"), lastWorking = null)
        assertEquals(listOf("es-US", "es-AR"), WakeLanguages.installedFirst(listOf("en-US", "es_AR", "es-US"), preferred))
        assertTrue(WakeLanguages.installedFirst(listOf("en-US"), preferred).isEmpty())
    }
}
