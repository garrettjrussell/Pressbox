package com.scorecheck.app.data

import android.content.Context
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * Keeps disc golf data on the phone so the page opens instantly: each season's event list (with
 * logos), DGPT logo lookups, and event winners (which never change once an event is over).
 */
class DiscGolfCache(context: Context) {
    private val dir = File(context.filesDir, "discgolf").apply { mkdirs() }

    data class Season(val events: List<DgEventSummary>, val savedAt: Instant)

    fun season(year: Int): Season? = read("season_$year.json") { o ->
        Season(
            events = o["events"].arr.orEmpty().mapNotNull { decodeEvent(it.obj) },
            savedAt = Instant.ofEpochMilli(o["savedAt"].str?.toLongOrNull() ?: 0),
        )
    }

    fun saveSeason(year: Int, events: List<DgEventSummary>, at: Instant = Instant.now()) = write(
        "season_$year.json",
        buildJsonObject {
            put("savedAt", at.toEpochMilli().toString())
            put("events", JsonArray(events.map(::encodeEvent)))
        },
    )

    fun dgpt(year: Int): Map<String, DgptScheduleItem> = read("dgpt_$year.json") { o ->
        o["items"].arr.orEmpty().mapNotNull { v ->
            val i = v.obj ?: return@mapNotNull null
            DgptScheduleItem(i["id"].str ?: return@mapNotNull null, i["title"].str ?: return@mapNotNull null, i["logo"].str)
        }.associateBy { it.pdgaId }
    }.orEmpty()

    fun saveDgpt(year: Int, items: Map<String, DgptScheduleItem>) = write(
        "dgpt_$year.json",
        buildJsonObject {
            put("items", JsonArray(items.values.map { d ->
                buildJsonObject { put("id", d.pdgaId); put("title", d.title); d.logoUrl?.let { put("logo", it) } }
            }))
        },
    )

    fun winners(): Map<String, List<DgWinner>> = read("winners.json") { o ->
        o.mapValues { (_, v) ->
            v.arr.orEmpty().mapNotNull { w ->
                val x = w.obj ?: return@mapNotNull null
                DgWinner(
                    division = x["division"].str ?: return@mapNotNull null,
                    name = x["name"].str ?: return@mapNotNull null,
                    shortName = x["short"].str ?: x["name"].str!!,
                    toPar = x["toPar"].int,
                    prize = x["prize"].str,
                )
            }
        }
    }.orEmpty()

    fun saveWinners(all: Map<String, List<DgWinner>>) = write(
        "winners.json",
        JsonObject(all.mapValues { (_, list) ->
            JsonArray(list.map { w ->
                buildJsonObject {
                    put("division", w.division); put("name", w.name); put("short", w.shortName)
                    w.toPar?.let { put("toPar", it) }; w.prize?.let { put("prize", it) }
                }
            })
        }),
    )

    private fun encodeEvent(e: DgEventSummary) = buildJsonObject {
        put("id", e.id); put("name", e.name)
        e.startDate?.let { put("start", it.toString()) }; e.endDate?.let { put("end", it.toString()) }
        e.tier?.let { put("tier", it) }; e.tierLabel?.let { put("tierLabel", it) }
        e.location?.let { put("location", it) }; e.players?.let { put("players", it) }
        e.logoUrl?.let { put("logo", it) }
    }

    private fun decodeEvent(o: JsonObject?): DgEventSummary? {
        o ?: return null
        return DgEventSummary(
            id = o["id"].str ?: return null,
            name = o["name"].str ?: return null,
            startDate = o["start"].str?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            endDate = o["end"].str?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            tier = o["tier"].str,
            tierLabel = o["tierLabel"].str,
            location = o["location"].str,
            players = o["players"].int,
            logoUrl = o["logo"].str,
        )
    }

    private fun <T> read(name: String, parse: (JsonObject) -> T): T? = runCatching {
        val f = File(dir, name)
        if (!f.exists()) return null
        espnJson.parseToJsonElement(f.readText()).obj?.let(parse)
    }.getOrNull()

    private fun write(name: String, json: JsonObject) {
        runCatching {
            val tmp = File(dir, "$name.tmp")
            tmp.writeText(json.toString())
            tmp.renameTo(File(dir, name))
        }
    }
}
