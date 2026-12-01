package com.meutreino.app.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * Ciclo de fichas: cada ficha concluída fica marcada até todas serem feitas;
 * aí começa um novo ciclo a partir da primeira.
 */
data class CycleInfo(
    /** Número do ciclo atual (1, 2, 3…). */
    val number: Int,
    /** Fichas concluídas no ciclo atual → quando foram feitas. */
    val doneAt: Map<Long, Long>,
    /** Em qual ciclo cada treino finalizado aconteceu (id do treino → ciclo). */
    val sessionCycle: Map<Long, Int>,
    /** Fichas do ciclo, na ordem. */
    val routineIds: List<Long>,
) {
    val doneCount: Int get() = routineIds.count { it in doneAt }
    val total: Int get() = routineIds.size
    val nextId: Long? get() = routineIds.firstOrNull { it !in doneAt }
}

object Stats {

    /** routineIds: fichas com exercícios, na ordem. finished: treinos finalizados. */
    fun cycle(routineIds: List<Long>, finished: List<WorkoutSession>): CycleInfo {
        val ids = routineIds.toSet()
        var number = 1
        val done = linkedMapOf<Long, Long>()
        val sessionCycle = mutableMapOf<Long, Int>()
        finished.filter { it.finishedAt != null }.sortedBy { it.startedAt }.forEach { s ->
            sessionCycle[s.id] = number
            val rid = s.routineId
            if (ids.isNotEmpty() && rid != null && rid in ids) {
                done[rid] = s.finishedAt ?: s.startedAt
                if (done.keys.containsAll(ids)) {
                    number++
                    done.clear()
                }
            }
        }
        return CycleInfo(number, done.toMap(), sessionCycle, routineIds)
    }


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

    const val DEFAULT_BODY_WEIGHT = 75.0

    /**
     * Gasto calórico estimado de um treino de musculação, pelo método MET
     * (kcal = MET × peso × horas). O MET sobe com a densidade do treino
     * (séries por hora): 3,5 leve/moderado, 5 intenso, 6 muito intenso.
     */
    fun estimateKcal(durationMs: Long, doneSets: Int, bodyWeightKg: Double): Int {
        val hours = (durationMs / 3_600_000.0).coerceIn(0.0, 3.0)
        if (hours <= 0.0 || doneSets == 0) return 0
        val density = doneSets / hours
        val met = when {
            density >= 30 -> 6.0
            density >= 18 -> 5.0
            else -> 3.5
        }
        return kotlin.math.round(met * bodyWeightKg * hours).toInt()
    }

    /**
     * Tempo gasto em cada bloco do treino: o intervalo entre uma série feita e a anterior
     * (execução + descanso) é contado para o exercício da série. Intervalos acima de 15 min são cortados.
     */
    fun timePerGroup(startedAt: Long, doneSets: List<Pair<Int, Long>>): Map<Int, Long> {
        val result = mutableMapOf<Int, Long>()
        var prev = startedAt
        doneSets.sortedBy { it.second }.forEach { (order, at) ->
            val d = (at - prev).coerceIn(0L, 15 * 60_000L)
            result[order] = (result[order] ?: 0L) + d
            prev = at
        }
        return result
    }

    /** Incremento sugerido de carga. */
    fun increment(weight: Double): Double = if (weight < 10) 1.0 else 2.5
}
