package id.xiaosystems.kostmanage.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface AppClock {
    fun now(): Instant
    fun today(zoneId: ZoneId): LocalDate
}

class SystemAppClock : AppClock {
    override fun now(): Instant = Instant.now()
    override fun today(zoneId: ZoneId): LocalDate = LocalDate.now(zoneId)
}
