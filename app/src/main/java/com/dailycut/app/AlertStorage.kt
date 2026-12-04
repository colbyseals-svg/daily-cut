package com.dailycut.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object AlertStorage {
    private const val PREFS_NAME = "daily_cut_native_v5"
    private const val KEY_PENDING = "pending_alerts"
    private const val KEY_RAW_LOG = "raw_alerts_log"
    private const val KEY_CAPTURE_ALL = "capture_all_dollar"
    private const val KEY_WATCHED = "watched_packages"
    private const val KEY_IGNORED = "ignored_packages"
    private const val KEY_LAST_SIG = "last_sig"
    private const val KEY_LAST_TIME = "last_time"

    private val DEFAULT_WATCHED = listOf(
        "com.chase.sig.android",
        "com.konylabs.capitalone",
        "com.americanexpress.android.acctsvcs.us",
        "com.citi.citimobile",
        "com.infonow.bofa",
        "com.wf.wellsfargomobile",
        "com.discoverfinancial.mobile",
        "com.google.android.apps.walletnfcrel",
        "com.paypal.android.p2pmobile",
        "com.venmo",
        "com.usbank.mobilebanking",
        "com.squareup.cash"
    )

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
    fun getCaptureAllDollar(ctx: Context): Boolean {
        return prefs(ctx).getBoolean(KEY_CAPTURE_ALL, true)
    }

    @Synchronized
    fun getWatchedPackages(ctx: Context): MutableSet<String> {
        val raw = prefs(ctx).getString(KEY_WATCHED, null)
        if (raw == null) return DEFAULT_WATCHED.toMutableSet()
        return parseStringSet(raw)
    }

    @Synchronized
    fun getIgnoredPackages(ctx: Context): MutableSet<String> {
        val raw = prefs(ctx).getString(KEY_IGNORED, "[]") ?: "[]"
        return parseStringSet(raw)
    }

    @Synchronized
    fun saveCaptureSettings(ctx: Context, jsonStr: String) {
        try {
            val obj = JSONObject(jsonStr)
            val editor = prefs(ctx).edit()
            if (obj.has("captureAllDollar")) {
                editor.putBoolean(KEY_CAPTURE_ALL, obj.getBoolean("captureAllDollar"))
            }
            if (obj.has("watchedPackages")) {
                editor.putString(KEY_WATCHED, obj.getJSONArray("watchedPackages").toString())
            }
            if (obj.has("ignoredPackages")) {
                editor.putString(KEY_IGNORED, obj.getJSONArray("ignoredPackages").toString())
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun getCaptureSettingsJson(ctx: Context): String {
        val obj = JSONObject()
        obj.put("captureAllDollar", getCaptureAllDollar(ctx))
        obj.put("watchedPackages", JSONArray(getWatchedPackages(ctx).toList()))
        obj.put("ignoredPackages", JSONArray(getIgnoredPackages(ctx).toList()))
        return obj.toString()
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

    private fun parseStringSet(jsonArrayStr: String): MutableSet<String> {
        val set = mutableSetOf<String>()
        try {
            val arr = JSONArray(jsonArrayStr)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "").trim()
                if (item.isNotEmpty()) set.add(item)
            }
        } catch (_: Exception) {
        }
        return set
    }
}
