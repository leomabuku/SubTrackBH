package com.leo.subtrackbh.data.seed

data class HistoricalBillingRepairRule(
    val durationDays: Int,
    val expectedAmount: Double,
    val amountPaid: Double,
    val discountAmount: Double,
    val discountReason: String
)

object HistoricalBillingRepair {
    private val rules = mapOf(
        "kuda" to HistoricalBillingRepairRule(
            durationDays = 60,
            expectedAmount = 100.0,
            amountPaid = 100.0,
            discountAmount = 0.0,
            discountReason = "Founders discounted 60-day plan"
        ),
        "mapalo" to HistoricalBillingRepairRule(
            durationDays = 60,
            expectedAmount = 100.0,
            amountPaid = 100.0,
            discountAmount = 0.0,
            discountReason = "Founders discounted 60-day plan"
        ),
        "mbalendo" to HistoricalBillingRepairRule(
            durationDays = 60,
            expectedAmount = 100.0,
            amountPaid = 100.0,
            discountAmount = 0.0,
            discountReason = "Founders discounted 60-day plan"
        ),
        "charles" to HistoricalBillingRepairRule(
            durationDays = 60,
            expectedAmount = 200.0,
            amountPaid = 150.0,
            discountAmount = 50.0,
            discountReason = "Two-month K150 promo"
        ),
        "joshua" to HistoricalBillingRepairRule(
            durationDays = 15,
            expectedAmount = 50.0,
            amountPaid = 50.0,
            discountAmount = 0.0,
            discountReason = ""
        ),
        "lenard" to HistoricalBillingRepairRule(
            durationDays = 15,
            expectedAmount = 50.0,
            amountPaid = 50.0,
            discountAmount = 0.0,
            discountReason = ""
        )
    )

    fun ruleFor(name: String): HistoricalBillingRepairRule? =
        rules[name.trim().lowercase()]
}
