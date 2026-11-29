package com.meutreino.app.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object Stats {

    fun toLocalDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Semanas seguidas (segunda a domingo) com pelo menos um treino. A semana atual ainda vale. */
    fun weekStreak(dates: List<Long>, today: LocalDate = LocalDate.now()): Int {
        val weeks = dates.map { weekStart(toLocalDate(it)) }.toSet()
        var week = weekStart(today)
        if (week !in weeks) week = week.minusWeeks(1)
        var count = 0
        while (week in weeks) {
            count++
            week = week.minusWeeks(1)
        }
        return count
    }

    fun countThisWeek(dates: List<Long>, today: LocalDate = LocalDate.now()): Int {
        val start = weekStart(today)
        return dates.count { !toLocalDate(it).isBefore(start) }
    }

    fun countThisMonth(dates: List<Long>, today: LocalDate = LocalDate.now()): Int =
        dates.count { val d = toLocalDate(it); d.year == today.year && d.month == today.month }

    fun daysSince(ms: Long, today: LocalDate = LocalDate.now()): Long =
        ChronoUnit.DAYS.between(toLocalDate(ms), today)

    /** 1RM estimado (fórmula de Epley). */
    fun estimated1Rm(weight: Double, reps: Int): Double =
        if (reps <= 1) weight else weight * (1 + reps / 30.0)

    /** Maior número da meta de reps: "8-12" → 12, "10" → 10. */
    fun topReps(target: String): Int? =
        Regex("\\d+").findAll(target).mapNotNull { it.value.toIntOrNull() }.lastOrNull()

    /** Próximo item do ciclo depois daquele que foi feito por último. */
    fun <T> nextInCycle(items: List<T>, isLast: (T) -> Boolean): T? {
        if (items.isEmpty()) return null
        val idx = items.indexOfFirst(isLast)
        return if (idx < 0) items.first() else items[(idx + 1) % items.size]
    }

    /** Incremento sugerido de carga. */
    fun increment(weight: Double): Double = if (weight < 10) 1.0 else 2.5
}
