package com.example.blue.feature.accounting

import com.example.blue.data.local.entity.AccountEntryWithCategory
import com.example.blue.data.repository.AccountPeriodSummary
import com.example.blue.model.AccountType
import com.example.blue.model.toAccountSummary
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

internal class AccountingCalendarMonth(entries: List<AccountEntryWithCategory>) {
    val entriesByDate = entries.groupBy { it.entry.entryDate }
    val daily = entriesByDate.mapValues { (_, items) -> items.map { it.entry }.toAccountSummary() }
    val summary = AccountPeriodSummary(
        incomeInCents = daily.values.sumOf { it.incomeInCents },
        expenseInCents = daily.values.sumOf { it.expenseInCents },
        entryCount = entries.size,
        recordDays = daily.size,
        largestExpenseInCents = entries.maxOfOrNull {
            if (it.entry.type == AccountType.EXPENSE) it.entry.amountInCents else 0L
        } ?: 0L,
    )
}

// Monday through Sunday, including only the adjacent dates needed to finish a week.
internal fun calendarWeeks(month: YearMonth): List<List<LocalDate>> {
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - 1
    val start = first.minusDays(leading.toLong())
    val weeks = (leading + month.lengthOfMonth() + 6) / 7
    return List(weeks * 7) { start.plusDays(it.toLong()) }.chunked(7)
}

// Inclusive upper bounds, in cents. A day with no spending stays unshaded.
internal fun calendarExpenseLevel(cents: Long): Int? = when {
    cents <= 0L -> null
    cents <= 2_000L -> 0
    cents <= 3_000L -> 1
    cents <= 5_000L -> 2
    cents <= 10_000L -> 3
    else -> 4
}

internal fun calendarExpenseLabel(cents: Long): String {
    if (cents <= 0) return ""
    val yuan = BigDecimal.valueOf(cents, 2)
    if (cents < 1_000_000) return yuan.toPlainString()
    // Use a compact unit in narrow cells only. The selected day always shows the exact total.
    val (places, unit) = when {
        cents >= 100_000_000_000_000 -> 12 to "万亿"
        cents >= 10_000_000_000 -> 8 to "亿"
        else -> 4 to "万"
    }
    val scaled = yuan.movePointLeft(places)
    val precision = (4 - scaled.precision() + scaled.scale()).coerceIn(0, 2)
    return scaled.setScale(precision, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + unit
}
