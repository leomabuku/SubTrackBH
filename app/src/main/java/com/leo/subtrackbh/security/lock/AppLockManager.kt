package com.leo.subtrackbh.security.lock

object AppLockManager {
    fun shouldHideBottomBar(route: String?): Boolean =
        route == "lock_gate" || route?.startsWith("subscriber_form") == true
}
