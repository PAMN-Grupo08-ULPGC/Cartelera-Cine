package es.ulpgc.pamn.carteleracine.backend.support

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Reloj de los tests: empieza en un instante fijo y solo avanza cuando el test lo pide (INF-11). */
class TestClock(private var now: Instant = Instant.parse("2026-12-01T10:00:00Z")) : Clock() {
    override fun instant(): Instant = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId): Clock = this

    fun advance(duration: Duration) { now = now.plus(duration) }
}
