package com.Obenkyo.data.settings

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import java.util.Locale

enum class AppLanguage(val code: String) {
    SYSTEM(""),
    INDONESIA("id"),
    ENGLISH("en"),
    JAPANESE("ja");

    companion object {
        fun fromStoredCode(code: String): AppLanguage {
            return when (code.lowercase()) {
                "id", "in" -> INDONESIA
                "ja" -> JAPANESE
                "en" -> ENGLISH
                else -> SYSTEM
            }
        }

        fun resolveEffective(
            storedCode: String,
            deviceLanguage: String = Locale.getDefault().language
        ): AppLanguage {
            val explicit = fromStoredCode(storedCode)
            if (explicit != SYSTEM) return explicit
            return when (deviceLanguage.lowercase()) {
                "id", "in" -> INDONESIA
                "ja" -> JAPANESE
                else -> ENGLISH
            }
        }

        fun toLocale(lang: AppLanguage): Locale = when (lang) {
            INDONESIA -> Locale.forLanguageTag("in")
            JAPANESE -> Locale.JAPANESE
            ENGLISH, SYSTEM -> Locale.ENGLISH
        }

        fun localizedResources(
            baseContext: Context,
            storedCode: String
        ): Resources {
            val effective = resolveEffective(storedCode)
            val locale = toLocale(effective)
            val config = Configuration(baseContext.resources.configuration)
            config.setLocale(locale)
            return baseContext.createConfigurationContext(config).resources
        }
    }
}
