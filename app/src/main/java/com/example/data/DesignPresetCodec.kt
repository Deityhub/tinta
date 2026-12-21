package com.example.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.util.zip.CRC32

/**
 * Encodes and decodes Design Studio procedural presets as compact, checksummed
 * shareable codes (`TINTA1:<base64>`) or raw JSON so users can share or back up
 * designs separately from full-resolution images.
 */
object DesignPresetCodec {
    private const val PREFIX = "TINTA1:"
    private const val VERSION = 1

    fun encodeToCode(config: ProceduralConfig): String {
        val json = encodeToJson(config)
        val payload = json.toByteArray(Charsets.UTF_8)
        val checksum = CRC32().apply { update(payload) }.value.toInt()
        val withCheck = ByteArray(payload.size + 4)
        withCheck[0] = ((checksum ushr 24) and 0xFF).toByte()
        withCheck[1] = ((checksum ushr 16) and 0xFF).toByte()
        withCheck[2] = ((checksum ushr 8) and 0xFF).toByte()
        withCheck[3] = (checksum and 0xFF).toByte()
        System.arraycopy(payload, 0, withCheck, 4, payload.size)
        val encoded = Base64.encodeToString(withCheck, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return "$PREFIX$encoded"
    }

    fun encodeToJson(config: ProceduralConfig): String {
        val stopsArray = JSONArray().apply {
            config.hexStops.take(6).forEach { put(normalizeHex(it)) }
        }
        return JSONObject().apply {
            put("v", VERSION)
            put("pattern", config.pattern.name)
            put("stops", stopsArray)
            put("seed", config.seed)
            put("grain", config.softGrain.toDouble())
            put("scale", config.patternScale.toDouble())
        }.toString()
    }

    fun decode(rawInput: String): Result<ProceduralConfig> = runCatching {
        val trimmed = rawInput.trim()
        require(trimmed.isNotEmpty()) { "Paste a Tinta preset code to import." }

        val jsonString = when {
            trimmed.startsWith(PREFIX, ignoreCase = true) -> {
                val body = trimmed.substring(PREFIX.length).trim()
                require(body.isNotEmpty()) { "This preset code is incomplete." }
                val bytes = Base64.decode(body, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                require(bytes.size > 4) { "This preset code appears damaged." }
                val expectedCrc = ((bytes[0].toInt() and 0xFF) shl 24) or
                    ((bytes[1].toInt() and 0xFF) shl 16) or
                    ((bytes[2].toInt() and 0xFF) shl 8) or
                    (bytes[3].toInt() and 0xFF)
                val payload = bytes.copyOfRange(4, bytes.size)
                val actualCrc = CRC32().apply { update(payload) }.value.toInt()
                require(actualCrc == expectedCrc) { "This preset code was altered or cut off. Copy it again and retry." }
                String(payload, Charsets.UTF_8)
            }
            trimmed.startsWith("{") -> trimmed
            else -> throw IllegalArgumentException("Unrecognized preset format. Codes start with TINTA1:.")
        }

        val json = JSONObject(jsonString)
        val patternName = json.optString("pattern", ProceduralPattern.MESH_GRADIENT.name)
        val pattern = ProceduralPattern.entries.firstOrNull { it.name == patternName }
            ?: ProceduralPattern.MESH_GRADIENT

        val stopsJson = json.optJSONArray("stops")
        val stops = buildList {
            if (stopsJson != null) {
                for (i in 0 until stopsJson.length().coerceAtMost(4)) {
                    val rawHex = stopsJson.optString(i)
                    if (ProceduralConfig.parseHexOrNull(rawHex) != null) {
                        add(normalizeHex(rawHex))
                    }
                }
            }
        }
        val finalStops = when {
            stops.size >= 4 -> stops.take(4)
            stops.size >= 2 -> {
                val defaults = ProceduralPresets.palettes.first().hexColors
                (stops + defaults.drop(stops.size)).take(4)
            }
            else -> ProceduralPresets.palettes.first().hexColors
        }

        val seed = json.optLong("seed", 104729L)
        val grain = json.optDouble("grain", 0.14).toFloat().coerceIn(0f, 0.5f)
        val scale = json.optDouble("scale", 0.65).toFloat().coerceIn(0.25f, 1.5f)

        ProceduralConfig(
            pattern = pattern,
            hexStops = finalStops,
            seed = seed,
            softGrain = grain,
            patternScale = scale,
        )
    }

    private fun normalizeHex(raw: String): String {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        return if (cleaned.length == 6 || cleaned.length == 8) "#$cleaned" else "#5642E6"
    }
}
