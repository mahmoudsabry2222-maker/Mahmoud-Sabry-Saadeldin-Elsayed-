package com.example

import com.example.core.util.CurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyFormatterTest {

    @Test
    fun normalizeCurrencyCode_defaultsBlankAndNullToEgp() {
        assertEquals("EGP", CurrencyFormatter.DEFAULT_CURRENCY)
        assertEquals("EGP", CurrencyFormatter.normalizeCurrencyCode(null))
        assertEquals("EGP", CurrencyFormatter.normalizeCurrencyCode(""))
        assertEquals("EGP", CurrencyFormatter.normalizeCurrencyCode("   "))
        assertEquals("EGP", CurrencyFormatter.normalizeCurrencyCode("egp"))
        assertEquals("USD", CurrencyFormatter.normalizeCurrencyCode(" usd "))
    }

    @Test
    fun formatPrice_formatsEgpInEnglishAndArabic() {
        assertEquals("EGP 500", CurrencyFormatter.formatPrice(500.0, currency = "EGP", isArabic = false))
        assertEquals("500 ج.م", CurrencyFormatter.formatPrice(500.0, currency = "EGP", isArabic = true))
        assertEquals("EGP 1,250", CurrencyFormatter.formatPrice(1250.0, currency = null, isArabic = false))
        assertEquals("1,250.50 ج.م", CurrencyFormatter.formatPrice(1250.5, currency = "EGP", isArabic = true))
    }

    @Test
    fun formatPrice_handlesPriceOnRequestAndPreservesLegacyNonEgpCodesWithoutFx() {
        assertEquals(
            "Price on Request",
            CurrencyFormatter.formatPrice(0.0, currency = "EGP", isArabic = false, isPriceOnRequest = true)
        )
        assertEquals(
            "السعر عند الطلب",
            CurrencyFormatter.formatPrice(0.0, currency = "EGP", isArabic = true, isPriceOnRequest = true)
        )

        // Legacy non-EGP currency codes must stay explicitly preserved without invented FX conversion
        assertEquals("USD 450", CurrencyFormatter.formatPrice(450.0, currency = "USD", isArabic = false))
        assertEquals("450 USD", CurrencyFormatter.formatPrice(450.0, currency = "USD", isArabic = true))
    }

    @Test
    fun formatTrainingFee_handlesFreeZeroAndPaidEgpFees() {
        assertEquals("Free", CurrencyFormatter.formatTrainingFee(0.0, "EGP", isArabic = false))
        assertEquals("مجاني", CurrencyFormatter.formatTrainingFee(0.0, "EGP", isArabic = true))
        assertEquals("EGP 850", CurrencyFormatter.formatTrainingFee(850.0, "EGP", isArabic = false))
        assertEquals("850 ج.م", CurrencyFormatter.formatTrainingFee(850.0, "EGP", isArabic = true))
    }

    @Test
    fun displaySymbol_returnsLocalizedShortLabels() {
        assertEquals("EGP", CurrencyFormatter.displaySymbol("EGP", isArabic = false))
        assertEquals("ج.م", CurrencyFormatter.displaySymbol("EGP", isArabic = true))
        assertEquals("EUR", CurrencyFormatter.displaySymbol("eur", isArabic = false))
        assertEquals("EUR", CurrencyFormatter.displaySymbol("eur", isArabic = true))
    }
}
