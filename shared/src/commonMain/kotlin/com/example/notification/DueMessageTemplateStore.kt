package com.example.notification

import com.example.platform.KeyValueStore
import com.example.platform.keyValueStore
import com.example.ui.components.formatTaka

/** বকেয়া তাগাদা মেসেজের ডিফল্ট টেমপ্লেট সংরক্ষণ (Android: SharedPreferences, iOS: NSUserDefaults) */
class DueMessageTemplateStore(private val prefs: KeyValueStore = keyValueStore("due_message_template")) {

    fun get(): String =
        prefs.getString(KEY_TEMPLATE, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_TEMPLATE

    fun save(template: String) {
        prefs.edit { putString(KEY_TEMPLATE, template.trim()) }
    }

    companion object {
        private const val KEY_TEMPLATE = "template"

        const val TAG_CUSTOMER = "[Customer Name]"
        const val TAG_BUSINESS = "[Business Name]"
        const val TAG_DUE = "[Due Amount]"

        const val DEFAULT_TEMPLATE =
            "আসসালামু আলাইকুম $TAG_CUSTOMER ভাই/আপা, '$TAG_BUSINESS' থেকে আপনার মোট বকেয়া " +
                "টাকার পরিমাণ $TAG_DUE। অনুগ্রহ করে বিকাশ, নগদ বা ক্যাশে বকেয়া পরিশোধ করার অনুরোধ রইল। ধন্যবাদ!"

        fun fill(template: String, customerName: String, businessName: String, due: Double): String =
            template
                .replace(TAG_CUSTOMER, customerName)
                .replace(TAG_BUSINESS, businessName)
                .replace(TAG_DUE, formatTaka(due))
    }
}
