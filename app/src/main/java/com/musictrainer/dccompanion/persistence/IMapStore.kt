package com.musictrainer.dccompanion.persistence

import android.content.Context

/** Keeps the reference (SAF URI as text) of the map image chosen by the user; the image itself is never copied. */
interface IMapStore {
    fun load(): String?
    fun save(uri: String?)
}

class PrefsMapStore(context: Context) : IMapStore {
    private val prefs = context.getSharedPreferences("map", Context.MODE_PRIVATE)

    override fun load(): String? = prefs.getString(KEY_URI, null)

    override fun save(uri: String?) {
        prefs.edit().apply { if (uri == null) remove(KEY_URI) else putString(KEY_URI, uri) }.apply()
    }

    private companion object {
        const val KEY_URI = "mapUri"
    }
}
