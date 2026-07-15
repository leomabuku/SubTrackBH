package com.leo.subtrackbh.core.security.pin

object PinManager {
    fun isValidPinShape(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }
}
