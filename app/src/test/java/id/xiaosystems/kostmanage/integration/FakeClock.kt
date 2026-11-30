package id.xiaosystems.kostmanage.integration

import id.xiaosystems.kostmanage.core.time.AppClock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FakeClock(
    var currentDate: LocalDate = LocalDate.of(2026, 11, 28),
    var currentInstant: Instant = Instant.parse("2026-11-28T07:00:00Z")
) : AppClock {
    override fun now(): Instant = currentInstant
    override fun today(zoneId: ZoneId): LocalDate = currentDate
}
