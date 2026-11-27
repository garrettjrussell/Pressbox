package com.scorecheck.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

// Lenient accessors for ESPN's undocumented JSON: anything missing or mistyped becomes null.
internal val espnJson = Json { ignoreUnknownKeys = true; isLenient = true }

internal val JsonElement?.obj: JsonObject? get() = this as? JsonObject
internal val JsonElement?.arr: JsonArray? get() = this as? JsonArray
internal val JsonElement?.str: String? get() = (this as? JsonPrimitive)?.contentOrNull
internal val JsonElement?.int: Int? get() = str?.toDoubleOrNull()?.toInt()
internal val JsonElement?.bool: Boolean? get() = str?.toBooleanStrictOrNull()

/** ESPN uses ISO-8601 with or without seconds, e.g. "2026-11-28T17:00Z". */
internal fun parseInstant(s: String?): Instant? {
    if (s.isNullOrBlank()) return null
    return runCatching { Instant.parse(s) }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mmX")).toInstant() }.getOrNull()
}
