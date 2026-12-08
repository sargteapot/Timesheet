package nz.co.fordwalls.timesheet.data.model

import java.time.LocalDate

/** Explicitly dated compensation profile. No historical dates are inferred. */
data class PayRate(
    val effectiveDate: LocalDate,
    val hourlyRate: Float,
    val hourlyAllowanceRate: Float = 0f,
    val toolAllowanceAmount: Float = 0f,
    val toolAllowanceBasis: ToolAllowanceBasis = ToolAllowanceBasis.PER_WORK_WEEK,
    val overtimeEnabled: Boolean = false,
    val overtimeThreshold: Float = 40f,
    val overtimeMultiplier: Float = 1.5f,
    val nightAllowance: Float = 30f,
    val callOutMinimum: Float = 3f
) {
    init {
        require(listOf(hourlyRate, hourlyAllowanceRate, toolAllowanceAmount, overtimeThreshold,
            overtimeMultiplier, nightAllowance, callOutMinimum).all { it.isFinite() && it >= 0f })
    }
    fun applyTo(settings: UserSettings) = settings.copy(hourlyRate = hourlyRate,
        hourlyAllowanceRate = hourlyAllowanceRate, toolAllowanceAmount = toolAllowanceAmount,
        toolAllowanceBasis = toolAllowanceBasis, overtimeThresholdEnabled = overtimeEnabled,
        weeklyOvertimeHours = overtimeThreshold, overtimeMultiplier = overtimeMultiplier,
        nightShiftAllowanceAmount = nightAllowance, callOutMinimumHours = callOutMinimum)
    companion object {
        fun fromSettings(date: LocalDate, settings: UserSettings) = PayRate(date,
            settings.hourlyRate ?: 0f, settings.hourlyAllowanceRate, settings.toolAllowanceAmount,
            settings.toolAllowanceBasis, settings.overtimeThresholdEnabled, settings.weeklyOvertimeHours,
            settings.overtimeMultiplier, settings.nightShiftAllowanceAmount, settings.callOutMinimumHours)
    }
}

/** Stable text codec shared by DataStore and verified XLSX backups. */
object PayRateHistory {
    fun encode(rates: List<PayRate>): String {
        require(rates.size <= 250 && rates.map { it.effectiveDate }.distinct().size == rates.size)
        return rates.sortedBy { it.effectiveDate }.joinToString(";") { r ->
            listOf(r.effectiveDate, r.hourlyRate, r.hourlyAllowanceRate, r.toolAllowanceAmount,
                r.toolAllowanceBasis.name, r.overtimeEnabled, r.overtimeThreshold,
                r.overtimeMultiplier, r.nightAllowance, r.callOutMinimum).joinToString(",")
        }.also { require(it.length <= 30000) }
    }
    fun decode(value: String): List<PayRate> {
        if (value.isBlank()) return emptyList()
        val rates = value.split(";").map { row ->
            val p = row.split(",")
            require(p.size == 10) { "Invalid pay history row" }
            PayRate(LocalDate.parse(p[0]), p[1].toFloat(), p[2].toFloat(), p[3].toFloat(),
                ToolAllowanceBasis.valueOf(p[4]), p[5].toBooleanStrict(), p[6].toFloat(),
                p[7].toFloat(), p[8].toFloat(), p[9].toFloat())
        }.sortedBy { it.effectiveDate }
        require(rates.size <= 250 && rates.map { it.effectiveDate }.distinct().size == rates.size)
        return rates
    }
    fun at(rates: List<PayRate>, date: LocalDate): PayRate? =
        rates.filter { !it.effectiveDate.isAfter(date) }.maxByOrNull { it.effectiveDate }
}
