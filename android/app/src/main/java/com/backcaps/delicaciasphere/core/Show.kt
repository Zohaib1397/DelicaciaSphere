package com.backcaps.delicaciasphere.core

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Show {
    /** "1250.00" -> "Rs. 1,250" */
    fun money(text: String): String {
        val value = text.toBigDecimalOrNull() ?: return "Rs. $text"
        val whole = value.stripTrailingZeros().scale() <= 0
        return "Rs. " + DecimalFormat(if (whole) "#,##0" else "#,##0.00", DecimalFormatSymbols(Locale.US)).format(value)
    }
    fun isZero(text: String?) = (text?.toBigDecimalOrNull() ?: BigDecimal.ZERO).signum() == 0
    fun percent(text: String) = (text.toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString() ?: text) + "% off"
    fun distance(km: Double?) = km?.let { String.format(Locale.US, "%.1f km", it) }

    fun time(iso: String?, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = runCatching { OffsetDateTime.parse(iso).atZoneSameInstant(zone) }.getOrNull() ?: return ""
        return t.format(DateTimeFormatter.ofPattern(if (t.toLocalDate() == LocalDate.now(zone)) "h:mm a" else "d MMM, h:mm a", Locale.getDefault()))
    }

    fun deliveryType(value: String) = when (value) { "delivery" -> "Home delivery"; "dine_in" -> "Dine in"; "pickup" -> "Takeaway"; else -> value }

    /** Pictures name their smaller copies in `?copies=400,800,1200`: `name-400.webp` beside `name.jpg`. */
    fun image(url: String?, width: Int): String? {
        val copies = url?.substringAfter("copies=", "").orEmpty().substringBefore('&').split(',').mapNotNull { it.toIntOrNull() }.sorted()
        if (url == null || copies.isEmpty()) return url
        return url.substringBefore('?').substringBeforeLast('.') + "-${copies.firstOrNull { it >= width } ?: copies.last()}.webp"
    }

    /** "300 1234567", "+92 300 1234567" and "0300-1234567" all become "03001234567", as the API wants it. */
    fun localPhone(text: String): String {
        var digits = text.filter { it in '0'..'9' }
        if (digits.startsWith("0092")) digits = digits.drop(4) else if (digits.startsWith("92") && digits.length == 12) digits = digits.drop(2)
        digits = digits.removePrefix("0")
        return if (digits.isEmpty()) "" else "0$digits"
    }
}
