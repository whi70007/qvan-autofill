package com.fides.qvanautofill

import android.content.Context
import android.graphics.Rect
import org.json.JSONObject

data class ScannedField(
    val packageName: String,
    val index: Int,
    val viewId: String,
    val hint: String,
    val bounds: Rect
)

object MappingStorage {
    private const val PREF_NAME = "van_mapping_profiles"

    fun saveProfile(context: Context, packageName: String, mapping: Map<String, String>) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val json = JSONObject(mapping)
        prefs.edit().putString(packageName, json.toString()).apply()
    }

    fun getProfile(context: Context, packageName: String): Map<String, String> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(packageName, null) ?: return emptyMap()
        val json = JSONObject(raw)
        val result = mutableMapOf<String, String>()
        json.keys().forEach { key ->
            result[key] = json.getString(key)
        }
        return result
    }
}
