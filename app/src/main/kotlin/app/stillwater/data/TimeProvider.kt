package app.stillwater.data

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** All "what day is it" questions go through here so day rollover is consistent and testable. */
@Singleton
class TimeProvider @Inject constructor(private val clock: Clock) {
    val zone: ZoneId get() = clock.zone
    fun now(): Long = clock.millis()
    fun today(): LocalDate = LocalDate.now(clock)
    fun todayKey(): String = today().toString()
    fun startOfDay(day: LocalDate = today()): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Emits today's date now and again each local midnight. */
    fun todayFlow(): Flow<LocalDate> = flow {
        while (true) {
            emit(today())
            val next = ZonedDateTime.now(clock).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((next - now()).coerceIn(1_000L, 24 * 3_600_000L) + 500)
        }
    }
}
