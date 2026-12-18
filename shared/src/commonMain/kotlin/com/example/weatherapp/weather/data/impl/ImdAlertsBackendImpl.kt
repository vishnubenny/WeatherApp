package com.example.weatherapp.weather.data.impl

import com.example.weatherapp.weather.data.backend.ImdAlertsBackend
import com.example.weatherapp.weather.data.imd.ImdAlertsConfig
import com.example.weatherapp.weather.data.model.ImdDistrictWarningRecord
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

class ImdAlertsBackendImpl(
    private val client: HttpClient,
    private val config: ImdAlertsConfig
) : ImdAlertsBackend {

    override suspend fun getDistrictWarnings(): List<ImdDistrictWarningRecord> {
        if (!config.canFetch) return emptyList()

        val payload = client.get("https://api.imd.gov.in/api/v1/districtwarning") {
            header("x-api-key", config.apiKey)
            header("apikey", config.apiKey)
            parameter("api_key", config.apiKey)
        }.body<JsonElement>()

        return payload.toRecords()
    }

    private fun JsonElement.toRecords(): List<ImdDistrictWarningRecord> = when (this) {
        is JsonArray -> mapNotNull { it.toRecordOrNull() }
        is JsonObject -> {
            when {
                containsKey("data") -> this["data"]?.jsonArray?.mapNotNull { it.toRecordOrNull() }.orEmpty()
                containsKey("records") -> this["records"]?.jsonArray?.mapNotNull { it.toRecordOrNull() }.orEmpty()
                containsKey("result") -> this["result"]?.jsonArray?.mapNotNull { it.toRecordOrNull() }.orEmpty()
                else -> listOfNotNull(toRecordOrNull())
            }
        }
        else -> emptyList()
    }

    private fun JsonElement.toRecordOrNull(): ImdDistrictWarningRecord? {
        val obj = this as? JsonObject ?: return null

        return ImdDistrictWarningRecord(
            objId = obj.stringOrNull("obj_id", "objId", "id"),
            district = obj.stringOrNull("district", "District"),
            state = obj.stringOrNull("state", "State"),
            issuedDate = obj.stringOrNull("Date", "date", "issuedDate"),
            issuedUtc = obj.stringOrNull("toi", "Time", "issuedUtc"),
            day1Codes = obj.stringOrNull("Day_1", "day_1", "day1"),
            day2Codes = obj.stringOrNull("Day_2", "day_2", "day2"),
            day3Codes = obj.stringOrNull("Day_3", "day_3", "day3"),
            day4Codes = obj.stringOrNull("Day_4", "day_4", "day4"),
            day5Codes = obj.stringOrNull("Day_5", "day_5", "day5"),
            day1Color = obj.intOrNull("Day1_Color", "Day_1_Color", "day1_color"),
            day2Color = obj.intOrNull("Day2_Color", "Day_2_Color", "day2_color"),
            day3Color = obj.intOrNull("Day3_Color", "Day_3_Color", "day3_color"),
            day4Color = obj.intOrNull("Day4_Color", "Day_4_Color", "day4_color"),
            day5Color = obj.intOrNull("Day5_Color", "Day_5_Color", "day5_color")
        )
    }

    private fun JsonObject.stringOrNull(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key ->
            (this[key] as? JsonPrimitive)?.content?.takeIf { value -> value.isNotBlank() && value != "null" }
        }

    private fun JsonObject.intOrNull(vararg keys: String): Int? =
        stringOrNull(*keys)?.toIntOrNull()
}
