package com.leo.subtrackbh.core.util

import java.util.UUID

/** Stable cross-device identifiers for locally-created sync records. */
object RecordIds {
    fun new(prefix: String): String = "${prefix}_${UUID.randomUUID()}"
}
