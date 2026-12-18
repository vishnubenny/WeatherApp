package com.example.weatherapp.weather.data.model

data class ImdDistrictWarningRecord(
    val objId: String? = null,
    val district: String? = null,
    val state: String? = null,
    val issuedDate: String? = null,
    val issuedUtc: String? = null,
    val day1Codes: String? = null,
    val day2Codes: String? = null,
    val day3Codes: String? = null,
    val day4Codes: String? = null,
    val day5Codes: String? = null,
    val day1Color: Int? = null,
    val day2Color: Int? = null,
    val day3Color: Int? = null,
    val day4Color: Int? = null,
    val day5Color: Int? = null
)
