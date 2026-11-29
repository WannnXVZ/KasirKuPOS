package com.kasirkupos.app.core.format

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

object RupiahFormatter {
    private val symbols = DecimalFormatSymbols().apply {
        groupingSeparator = '.'
    }

    fun format(amount: Long): String {
        val formatter = DecimalFormat("#,##0", symbols)
        val absFormatted = formatter.format(kotlin.math.abs(amount))
        return if (amount < 0) "-Rp $absFormatted" else "Rp $absFormatted"
    }
}
