package com.example

import com.example.network.IpGeoResolver
import com.example.network.OfflineGeoDatabase
import com.example.util.FlagUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CountryDetectionTest {

    @Test
    fun testEmojiFlagExtraction() {
        assertEquals("DE", FlagUtils.extractCountryCodeFromEmoji("🇩🇪 HighSpeed Frankfurt"))
        assertEquals("FI", FlagUtils.extractCountryCodeFromEmoji("Node [🇫🇮] Helsinki"))
        assertEquals("NL", FlagUtils.extractCountryCodeFromEmoji("Amsterdam 🇳🇱 Node 01"))
        assertEquals("US", FlagUtils.extractCountryCodeFromEmoji("🇺🇸 Silicon Valley"))
        assertEquals("TR", FlagUtils.extractCountryCodeFromEmoji("Istanbul 🇹🇷"))
        assertEquals("IR", FlagUtils.extractCountryCodeFromEmoji("🇮🇷 Hamrah Avval"))
    }

    @Test
    fun testOfflineSubnetDatabase() {
        assertEquals("FI", OfflineGeoDatabase.lookupSubnetCountry("95.216.12.34"))
        assertEquals("FI", OfflineGeoDatabase.lookupSubnetCountry("65.21.99.100"))
        assertEquals("DE", OfflineGeoDatabase.lookupSubnetCountry("168.119.5.10"))
        assertEquals("DE", OfflineGeoDatabase.lookupSubnetCountry("159.69.45.1"))
        assertEquals("NL", OfflineGeoDatabase.lookupSubnetCountry("188.166.20.5"))
        assertEquals("FR", OfflineGeoDatabase.lookupSubnetCountry("51.15.8.12"))
        assertEquals("IR", OfflineGeoDatabase.lookupSubnetCountry("185.143.1.1"))
        assertEquals("TR", OfflineGeoDatabase.lookupSubnetCountry("185.93.10.5"))
    }

    @Test
    fun testInferLocationFromNamePatterns() {
        // Germany patterns
        assertEquals("DE", IpGeoResolver.inferLocationFromName("DE-01-Frankfurt").countryCode)
        assertEquals("DE", IpGeoResolver.inferLocationFromName("[DE] Cloud Node").countryCode)
        assertEquals("DE", IpGeoResolver.inferLocationFromName("سرور پرسرعت آلمان").countryCode)
        assertEquals("DE", IpGeoResolver.inferLocationFromName("hetzner-falkenstein-vm").countryCode)

        // Netherlands patterns
        assertEquals("NL", IpGeoResolver.inferLocationFromName("Amsterdam-Direct-(NL)").countryCode)
        assertEquals("NL", IpGeoResolver.inferLocationFromName("هلند اختصاصی").countryCode)

        // Finland patterns
        assertEquals("FI", IpGeoResolver.inferLocationFromName("Helsinki-FI-01").countryCode)
        assertEquals("FI", IpGeoResolver.inferLocationFromName("سرور فنلاند").countryCode)

        // USA patterns
        assertEquals("US", IpGeoResolver.inferLocationFromName("US-Ashburn-Fast").countryCode)
        assertEquals("US", IpGeoResolver.inferLocationFromName("آمریکا نامحدود").countryCode)

        // UK patterns
        assertEquals("GB", IpGeoResolver.inferLocationFromName("UK-London-Direct").countryCode)
        assertEquals("GB", IpGeoResolver.inferLocationFromName("سرور انگلستان").countryCode)

        // Turkey patterns
        assertEquals("TR", IpGeoResolver.inferLocationFromName("TR-Istanbul").countryCode)
        assertEquals("TR", IpGeoResolver.inferLocationFromName("ترکیه").countryCode)
    }

    @Test
    fun testDisplayNamePersianMapping() {
        assertEquals("آلمان", FlagUtils.getCountryDisplayName("DE"))
        assertEquals("فنلاند", FlagUtils.getCountryDisplayName("FI"))
        assertEquals("هلند", FlagUtils.getCountryDisplayName("NL"))
        assertEquals("آمریکا", FlagUtils.getCountryDisplayName("US"))
        assertEquals("انگلستان", FlagUtils.getCountryDisplayName("GB"))
        assertEquals("ترکیه", FlagUtils.getCountryDisplayName("TR"))
        assertEquals("فرانسه", FlagUtils.getCountryDisplayName("FR"))
        assertEquals("ایران", FlagUtils.getCountryDisplayName("IR"))
        assertEquals("کانادا", FlagUtils.getCountryDisplayName("CA"))
    }
}
