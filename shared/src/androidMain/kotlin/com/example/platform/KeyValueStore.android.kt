package com.example.platform

import android.content.Context
import android.content.SharedPreferences

/** SharedPreferences with the same file names the app always used. */
private class SharedPrefsStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getBoolean(key: String, default: Boolean) = prefs.getBoolean(key, default)
    override fun getString(key: String, default: String?): String? = prefs.getString(key, default)
    override fun getInt(key: String, default: Int) = prefs.getInt(key, default)
    override fun getLong(key: String, default: Long) = prefs.getLong(key, default)
    override fun contains(key: String) = prefs.contains(key)

    override fun edit(block: KeyValueStore.Editor.() -> Unit) {
        val editor = prefs.edit()
        object : KeyValueStore.Editor {
            override fun putBoolean(key: String, value: Boolean) { editor.putBoolean(key, value) }
            override fun putString(key: String, value: String) { editor.putString(key, value) }
            override fun putInt(key: String, value: Int) { editor.putInt(key, value) }
            override fun putLong(key: String, value: Long) { editor.putLong(key, value) }
        }.block()
        editor.apply()
    }

    override fun clear() {
        prefs.edit().clear().apply()
    }
}

actual fun keyValueStore(name: String): KeyValueStore =
    SharedPrefsStore(appContext.getSharedPreferences(name, Context.MODE_PRIVATE))
