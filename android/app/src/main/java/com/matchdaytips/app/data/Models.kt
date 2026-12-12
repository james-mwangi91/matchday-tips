package com.matchdaytips.app.data

import org.json.JSONArray
import org.json.JSONObject

data class Leg(
    val league: String,
    val home: String,
    val away: String,
    val kickoff: String,
    val label: String,
    val odds: Double,
    val approxOdds: Boolean,
    val confidence: Int,
    val reason: String,
    val result: String,
    val score: String?,
)

data class Slip(
    val id: String,
    val title: String,
    val subtitle: String,
    val legs: List<Leg>,
    val totalOdds: Double?,
    val winChance: Int?,
    val status: String,
)

data class SlipRecord(val won: Int, val lost: Int)

data class Record(
    val days: Int,
    val slips: Map<String, SlipRecord>,
    val legsWon: Int,
    val legsLost: Int,
)

data class Day(val date: String, val slips: List<Slip>)

data class Tips(
    val date: String,
    val generatedAt: String,
    val aiReviewed: Boolean,
    val fixturesScanned: Int,
    val slips: List<Slip>,
    val record: Record?,
    val recent: List<Day>,
)

data class LiveMatch(
    val enabled: Boolean,
    val title: String,
    val competition: String,
    val kickoff: String,
    val url: String,
    val buttonText: String,
)

data class AdsConfig(val enabled: Boolean, val bannerUnitId: String)

data class AppConfig(
    val notice: String,
    val live: LiveMatch?,
    val ads: AdsConfig,
)

// ---- Parsing (org.json keeps the app free of extra libraries) ----

private fun JSONObject.str(name: String) = if (isNull(name)) "" else optString(name, "")

private inline fun <T> JSONArray?.mapObjects(f: (JSONObject) -> T): List<T> =
    if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }

private fun parseLeg(o: JSONObject) = Leg(
    league = o.str("league"),
    home = o.str("home"),
    away = o.str("away"),
    kickoff = o.str("kickoff"),
    label = o.str("label"),
    odds = o.optDouble("odds", 0.0),
    approxOdds = o.optBoolean("approxOdds", false),
    confidence = o.optInt("confidence", 0),
    reason = o.str("reason"),
    result = o.optString("result", "pending"),
    score = o.str("score").ifBlank { null },
)

private fun parseSlip(o: JSONObject) = Slip(
    id = o.str("id"),
    title = o.str("title"),
    subtitle = o.str("subtitle"),
    legs = o.optJSONArray("legs").mapObjects(::parseLeg),
    totalOdds = if (o.isNull("totalOdds")) null else o.optDouble("totalOdds"),
    winChance = if (o.isNull("winChance")) null else o.optInt("winChance"),
    status = o.optString("status", "pending"),
)

fun parseTips(json: String): Tips {
    val o = JSONObject(json)
    val rec = o.optJSONObject("record")?.let { r ->
        val slips = r.optJSONObject("slips")
        Record(
            days = r.optInt("days", 30),
            slips = slips?.keys()?.asSequence()?.associateWith { k ->
                val s = slips.getJSONObject(k)
                SlipRecord(s.optInt("won"), s.optInt("lost"))
            } ?: emptyMap(),
            legsWon = r.optInt("legsWon"),
            legsLost = r.optInt("legsLost"),
        )
    }
    return Tips(
        date = o.str("date"),
        generatedAt = o.str("generatedAt"),
        aiReviewed = o.optBoolean("aiReviewed", false),
        fixturesScanned = o.optInt("fixturesScanned", 0),
        slips = o.optJSONArray("slips").mapObjects(::parseSlip),
        record = rec,
        recent = o.optJSONArray("recent").mapObjects { d ->
            Day(d.str("date"), d.optJSONArray("slips").mapObjects(::parseSlip))
        },
    )
}

fun parseConfig(json: String): AppConfig {
    val o = JSONObject(json)
    val live = o.optJSONObject("live")?.let {
        LiveMatch(
            enabled = it.optBoolean("enabled", false),
            title = it.str("title"),
            competition = it.str("competition"),
            kickoff = it.str("kickoff"),
            url = it.str("url"),
            buttonText = it.str("buttonText").ifBlank { "Watch live" },
        )
    }
    val ads = o.optJSONObject("ads")
    return AppConfig(
        notice = o.str("notice"),
        live = live,
        ads = AdsConfig(
            enabled = ads?.optBoolean("enabled", false) ?: false,
            bannerUnitId = ads?.str("bannerUnitId") ?: "",
        ),
    )
}
