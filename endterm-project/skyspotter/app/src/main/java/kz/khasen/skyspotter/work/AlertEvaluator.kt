package kz.khasen.skyspotter.work

import kz.khasen.skyspotter.model.Aircraft
import kz.khasen.skyspotter.model.RadarSettings
import kz.khasen.skyspotter.model.WatchItem

data class RadarAlert(val aircraft: Aircraft, val reason: String, val watchItemId: Long? = null)

object AlertEvaluator {
    fun evaluate(
        previous: Set<String>,
        current: List<Aircraft>,
        watchlist: List<WatchItem>,
        settings: RadarSettings
    ): List<RadarAlert> {
        val newcomers = current.filter { it.icao24 !in previous }
        val alerts = mutableListOf<RadarAlert>()
        for (aircraft in newcomers) {
            if (aircraft.isEmergency) {
                alerts += RadarAlert(aircraft, "Squawk ${aircraft.squawk} — emergency")
                continue
            }
            val watchMatch = if (settings.notifyWatchlist) watchlist.firstOrNull { it.notify && it.matches(aircraft) } else null
            if (watchMatch != null) {
                alerts += RadarAlert(aircraft, "Watchlist: ${watchMatch.label.ifBlank { watchMatch.pattern }}", watchMatch.id)
                continue
            }
            if (settings.notifyNotable && aircraft.category.notable && !aircraft.onGround) {
                alerts += RadarAlert(aircraft, "${aircraft.category.label} aircraft nearby")
            }
        }
        return alerts
    }
}
