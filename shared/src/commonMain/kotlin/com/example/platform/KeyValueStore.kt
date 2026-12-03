package com.example.platform

/**
 * Tiny key–value store. Android: SharedPreferences with the same file names as before,
 * so existing settings, PINs and templates keep working. iOS: NSUserDefaults (one suite per name).
 */
interface KeyValueStore {
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getString(key: String, default: String?): String?
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun contains(key: String): Boolean

    /** Applies all writes in [block] together. */
    fun edit(block: Editor.() -> Unit)

    fun clear()

    interface Editor {
        fun putBoolean(key: String, value: Boolean)
        fun putString(key: String, value: String)
        fun putInt(key: String, value: Int)
        fun putLong(key: String, value: Long)
    }
}

/** Opens (or creates) the store called [name]. */
expect fun keyValueStore(name: String): KeyValueStore
