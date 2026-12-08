package com.example.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Shared veterinary currency formatting and EGP standardization helper.
 * Preserves any explicit legacy non-EGP currency code on stored records without
 * inventing exchange-rate conversions, while defaulting all EGP/blank prices to EGP.
 */
object CurrencyFormatter {

    const val DEFAULT_CURRENCY = "EGP"

    fun normalizeCurrencyCode(raw: String?): String {
        val trimmed = raw?.trim()?.uppercase(Locale.US).orEmpty()
        return if (trimmed.isBlank()) DEFAULT_CURRENCY else trimmed
    }

    fun formatAmountNumber(amount: Double): String {
        val symbols = DecimalFormatSymbols(Locale.US)
        val hasFraction = abs(amount - amount.toLong()) > 0.005
        val pattern = if (hasFraction) "#,##0.00" else "#,##0"
        return DecimalFormat(pattern, symbols).format(amount)
    }

    fun formatPrice(
        amount: Double,
        currency: String? = DEFAULT_CURRENCY,
        isArabic: Boolean = false,
        isPriceOnRequest: Boolean = false
    ): String {
        if (isPriceOnRequest) {
            return if (isArabic) "السعر عند الطلب" else "Price on Request"
        }
        val code = normalizeCurrencyCode(currency)
        val formattedNumber = formatAmountNumber(amount)
        return when {
            code == DEFAULT_CURRENCY && isArabic -> "$formattedNumber ج.م"
            code == DEFAULT_CURRENCY -> "EGP $formattedNumber"
            isArabic -> "$formattedNumber $code"
            else -> "$code $formattedNumber"
        }
    }

    fun formatTrainingFee(
        amount: Double,
        currencyCode: String? = DEFAULT_CURRENCY,
        isArabic: Boolean = false
    ): String {
        if (amount <= 0.0) {
            return if (isArabic) "مجاني" else "Free"
        }
        return formatPrice(amount = amount, currency = currencyCode, isArabic = isArabic)
    }

    fun currencyShortLabel(currency: String? = DEFAULT_CURRENCY, isArabic: Boolean = false): String {
        val code = normalizeCurrencyCode(currency)
        return if (code == DEFAULT_CURRENCY && isArabic) "ج.م" else code
    }

    fun displaySymbol(currency: String? = DEFAULT_CURRENCY, isArabic: Boolean = false): String {
        return currencyShortLabel(currency = currency, isArabic = isArabic)
    }
}
