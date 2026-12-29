package com.dailycut.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CardMatch(
    val cardId: String,
    val cardName: String,
    val matchedBy: String
)

object AlertStorage {
    private const val PREFS_NAME = "daily_cut_native_v5"
    private const val KEY_PENDING = "pending_alerts"
    private const val KEY_RAW_LOG = "raw_alerts_log"
    private const val KEY_CARD_RULES = "card_rules"
    private const val KEY_LAST_SIG = "last_sig"
    private const val KEY_LAST_TIME = "last_time"

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun isDuplicate(ctx: Context, signature: String, nowMs: Long): Boolean {
        val p = prefs(ctx)
        val lastSig = p.getString(KEY_LAST_SIG, "") ?: ""
        val lastTime = p.getLong(KEY_LAST_TIME, 0L)
        if (signature == lastSig && (nowMs - lastTime) < 15_000L) {
            return true
        }
        p.edit().putString(KEY_LAST_SIG, signature).putLong(KEY_LAST_TIME, nowMs).apply()
        return false
    }

    @Synchronized
    fun getCardRules(ctx: Context): JSONArray {
        val raw = prefs(ctx).getString(KEY_CARD_RULES, "[]") ?: "[]"
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    @Synchronized
    fun saveCaptureSettings(ctx: Context, jsonStr: String) {
        try {
            val obj = JSONObject(jsonStr)
            val editor = prefs(ctx).edit()
            if (obj.has("cardRules")) {
                editor.putString(KEY_CARD_RULES, obj.getJSONArray("cardRules").toString())
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun getCaptureSettingsJson(ctx: Context): String {
        val obj = JSONObject()
        obj.put("cardRules", getCardRules(ctx))
        return obj.toString()
    }

    /**
     * Matches a notification string against the user's configured card rules.
     * Pass 1: exact card number match (bounded so 4821 won't match $14821).
     * Pass 2: case-insensitive keyword match.
     */
    @Synchronized
    fun matchCardRule(ctx: Context, haystack: String): CardMatch? {
        val rules = getCardRules(ctx)
        if (rules.length() == 0) return null
        val lower = haystack.lowercase()

        // Pass 1: number matches take priority so multiple cards from the same bank route accurately
        for (i in 0 until rules.length()) {
            val card = rules.optJSONObject(i) ?: continue
            val cardId = card.optString("id", "")
            val cardName = card.optString("name", "")
            val numbers = card.optJSONArray("numbers") ?: continue
            for (j in 0 until numbers.length()) {
                val num = numbers.optString(j, "").trim()
                if (num.length < 2) continue
                val numRegex = Regex("(?<!\\d)${Regex.escape(num)}(?!\\d)")
                if (numRegex.containsMatchIn(haystack)) {
                    return CardMatch(cardId, cardName, "number:$num")
                }
            }
        }

        // Pass 2: keyword matches (case-insensitive)
        for (i in 0 until rules.length()) {
            val card = rules.optJSONObject(i) ?: continue
            val cardId = card.optString("id", "")
            val cardName = card.optString("name", "")
            val keywords = card.optJSONArray("keywords") ?: continue
            for (j in 0 until keywords.length()) {
                val kw = keywords.optString(j, "").trim()
                if (kw.length < 2) continue
                if (lower.contains(kw.lowercase())) {
                    return CardMatch(cardId, cardName, "keyword:$kw")
                }
            }
        }

        return null
    }

    @Synchronized
    fun appendRawAndPending(ctx: Context, alertObj: JSONObject, queueForIngest: Boolean) {
        val p = prefs(ctx)
        val rawArr = try {
            JSONArray(p.getString(KEY_RAW_LOG, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val newRaw = JSONArray()
        newRaw.put(alertObj)
        for (i in 0 until minOf(rawArr.length(), 39)) {
            newRaw.put(rawArr.get(i))
        }

        val editor = p.edit().putString(KEY_RAW_LOG, newRaw.toString())

        if (queueForIngest) {
            val pendingArr = try {
                JSONArray(p.getString(KEY_PENDING, "[]"))
            } catch (_: Exception) {
                JSONArray()
            }
            pendingArr.put(alertObj)
            editor.putString(KEY_PENDING, pendingArr.toString())
        }
        editor.apply()
    }

    @Synchronized
    fun consumePendingAlerts(ctx: Context): String {
        val p = prefs(ctx)
        val current = p.getString(KEY_PENDING, "[]") ?: "[]"
        if (current != "[]") {
            p.edit().putString(KEY_PENDING, "[]").apply()
        }
        return current
    }

    @Synchronized
    fun getRawAlertsLog(ctx: Context): String {
        return prefs(ctx).getString(KEY_RAW_LOG, "[]") ?: "[]"
    }

    @Synchronized
    fun clearRawAlertsLog(ctx: Context) {
        prefs(ctx).edit().putString(KEY_RAW_LOG, "[]").apply()
    }
}
