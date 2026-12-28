package com.symbiux.memory.data

import android.content.Context
import org.json.JSONArray

// One entry shown on the offline Open-source licences screen.
data class LicenceEntry(
    val name: String,
    val artifact: String,
    val version: String,
    val licence: String,
    val notice: String
)

// Reads licences.json created during the Gradle build. Works completely offline.
object LicenceLoader {
    fun load(context: Context): Result<List<LicenceEntry>> = runCatching {
        val raw = context.assets.open("licences.json").bufferedReader().use { it.readText() }
        val array = JSONArray(raw)
        buildList(array.length()) {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    LicenceEntry(
                        name = obj.optString("name"),
                        artifact = obj.optString("artifact"),
                        version = obj.optString("version"),
                        licence = obj.optString("licence"),
                        notice = obj.optString("notice")
                    )
                )
            }
        }
    }
}
