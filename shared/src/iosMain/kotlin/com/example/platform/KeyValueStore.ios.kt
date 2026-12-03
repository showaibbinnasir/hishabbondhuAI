package com.example.platform

import platform.Foundation.NSUserDefaults

/** NSUserDefaults, one suite per store name (mirrors one SharedPreferences file per name on Android). */
private class UserDefaultsStore(private val suite: String) : KeyValueStore {
    private val defaults: NSUserDefaults = NSUserDefaults(suiteName = suite)

    override fun getBoolean(key: String, default: Boolean): Boolean =
        if (contains(key)) defaults.boolForKey(key) else default

    override fun getString(key: String, default: String?): String? = defaults.stringForKey(key) ?: default

    override fun getInt(key: String, default: Int): Int =
        if (contains(key)) defaults.integerForKey(key).toInt() else default

    override fun getLong(key: String, default: Long): Long =
        if (contains(key)) defaults.integerForKey(key) else default

    override fun contains(key: String): Boolean = defaults.objectForKey(key) != null

    override fun edit(block: KeyValueStore.Editor.() -> Unit) {
        object : KeyValueStore.Editor {
            override fun putBoolean(key: String, value: Boolean) = defaults.setBool(value, forKey = key)
            override fun putString(key: String, value: String) = defaults.setObject(value, forKey = key)
            override fun putInt(key: String, value: Int) = defaults.setInteger(value.toLong(), forKey = key)
            override fun putLong(key: String, value: Long) = defaults.setInteger(value, forKey = key)
        }.block()
    }

    override fun clear() {
        defaults.dictionaryRepresentation().keys.forEach { key ->
            (key as? String)?.let { defaults.removeObjectForKey(it) }
        }
    }
}

private val stores = mutableMapOf<String, KeyValueStore>()

actual fun keyValueStore(name: String): KeyValueStore = stores.getOrPut(name) { UserDefaultsStore(name) }
