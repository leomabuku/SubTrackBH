package com.leo

data class PaymentConfig(
    val apiToken: String = "",
    val productionEnabled: Boolean = false,
    val publicBaseUrl: String = "",
    val mtn: MtnConfig = MtnConfig(),
    val airtel: AirtelConfig = AirtelConfig()
) {
    fun isProductionChannel(channel: PaymentChannel): Boolean = when (channel) {
        PaymentChannel.MTN_MOMO -> !mtn.targetEnvironment.equals("sandbox", true)
        PaymentChannel.AIRTEL_MONEY -> !airtel.baseUrl.contains("uat", ignoreCase = true)
    }

    companion object {
        fun fromEnvironment() = PaymentConfig(
            apiToken = env("SUBTRACK_BACKEND_API_TOKEN"),
            productionEnabled = env("SUBTRACK_PAYMENT_PRODUCTION_ENABLED").equals("true", true),
            publicBaseUrl = env("SUBTRACK_PUBLIC_BASE_URL").trimEnd('/'),
            mtn = MtnConfig.fromEnvironment(),
            airtel = AirtelConfig.fromEnvironment()
        )
    }
}

data class MtnConfig(
    val baseUrl: String = "https://sandbox.momodeveloper.mtn.com",
    val subscriptionKey: String = "",
    val apiUser: String = "",
    val apiKey: String = "",
    val targetEnvironment: String = "sandbox",
    val currency: String = "EUR"
) {
    val configured: Boolean get() = subscriptionKey.isNotBlank() && apiUser.isNotBlank() && apiKey.isNotBlank()

    companion object {
        fun fromEnvironment() = MtnConfig(
            baseUrl = env("MTN_MOMO_BASE_URL").ifBlank { "https://sandbox.momodeveloper.mtn.com" }.trimEnd('/'),
            subscriptionKey = env("MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY"),
            apiUser = env("MTN_MOMO_API_USER"),
            apiKey = env("MTN_MOMO_API_KEY"),
            targetEnvironment = env("MTN_MOMO_TARGET_ENVIRONMENT").ifBlank { "sandbox" },
            currency = env("MTN_MOMO_CURRENCY").ifBlank { if (env("MTN_MOMO_TARGET_ENVIRONMENT").equals("mtnzambia", true)) "ZMW" else "EUR" }
        )
    }
}

data class AirtelConfig(
    val baseUrl: String = "https://openapiuat.airtel.africa",
    val clientId: String = "",
    val clientSecret: String = "",
    val country: String = "ZM",
    val currency: String = "ZMW"
) {
    val configured: Boolean get() = clientId.isNotBlank() && clientSecret.isNotBlank()

    companion object {
        fun fromEnvironment() = AirtelConfig(
            baseUrl = env("AIRTEL_MONEY_BASE_URL").ifBlank { "https://openapiuat.airtel.africa" }.trimEnd('/'),
            clientId = env("AIRTEL_MONEY_CLIENT_ID"),
            clientSecret = env("AIRTEL_MONEY_CLIENT_SECRET"),
            country = env("AIRTEL_MONEY_COUNTRY").ifBlank { "ZM" },
            currency = env("AIRTEL_MONEY_CURRENCY").ifBlank { "ZMW" }
        )
    }
}

private fun env(name: String): String = System.getenv(name).orEmpty().trim()
