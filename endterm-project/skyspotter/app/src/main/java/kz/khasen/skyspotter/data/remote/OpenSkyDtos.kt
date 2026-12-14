package kz.khasen.skyspotter.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

@Serializable
data class OpenSkyStatesResponse(
    @SerialName("time") val time: Long,
    @SerialName("states") val states: List<JsonArray>? = null
)

data class StateVectorDto(
    val icao24: String,
    val callsign: String?,
    val originCountry: String,
    val timePosition: Long?,
    val lastContact: Long,
    val longitude: Double?,
    val latitude: Double?,
    val baroAltitude: Double?,
    val onGround: Boolean,
    val velocity: Double?,
    val trueTrack: Double?,
    val verticalRate: Double?,
    val geoAltitude: Double?,
    val squawk: String?,
    val category: Int?
) {
    companion object {
        fun fromJsonArray(row: JsonArray): StateVectorDto? {
            if (row.size < 17) return null
            val icao24 = row[0].str() ?: return null
            return StateVectorDto(
                icao24 = icao24,
                callsign = row[1].str()?.trim()?.takeIf { it.isNotEmpty() },
                originCountry = row[2].str() ?: "Unknown",
                timePosition = row[3].long(),
                lastContact = row[4].long() ?: 0L,
                longitude = row[5].dbl(),
                latitude = row[6].dbl(),
                baroAltitude = row[7].dbl(),
                onGround = row[8].bool() ?: false,
                velocity = row[9].dbl(),
                trueTrack = row[10].dbl(),
                verticalRate = row[11].dbl(),
                geoAltitude = row[13].dbl(),
                squawk = row[14].str(),
                category = row.getOrNull(17)?.int()
            )
        }

        private fun JsonElement.prim(): JsonPrimitive? = this as? JsonPrimitive
        private fun JsonElement.str(): String? = if (this is JsonNull) null else prim()?.contentOrNull
        private fun JsonElement.dbl(): Double? = if (this is JsonNull) null else prim()?.doubleOrNull
        private fun JsonElement.long(): Long? = if (this is JsonNull) null else prim()?.longOrNull
        private fun JsonElement.int(): Int? = if (this is JsonNull) null else prim()?.intOrNull
        private fun JsonElement.bool(): Boolean? = if (this is JsonNull) null else prim()?.booleanOrNull
    }
}

fun OpenSkyStatesResponse.vectors(): List<StateVectorDto> =
    states.orEmpty().mapNotNull { StateVectorDto.fromJsonArray(it) }
