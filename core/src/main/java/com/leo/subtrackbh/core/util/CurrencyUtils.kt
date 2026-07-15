package com.leo.subtrackbh.core.util

import java.util.Locale

object CurrencyUtils {
    fun format(amount: Double): String = "ZMW ${"%.2f".format(Locale.US, amount)}"

    fun compact(amount: Double): String = "K${"%.0f".format(Locale.US, amount)}"
}
