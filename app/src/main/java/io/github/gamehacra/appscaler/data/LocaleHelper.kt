package io.github.gamehacra.appscaler.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

data class AppLanguage(
    val tag: String,
    val nativeName: String,
    val englishName: String
)

object LocaleHelper {
    private const val PREFS_NAME = "appscaler_settings"
    private const val KEY_LANGUAGE = "app_language"

    val SUPPORTED_LANGUAGES: List<AppLanguage> = listOf(
        AppLanguage("en", "English", "English"),
        AppLanguage("es", "Español", "Spanish"),
        AppLanguage("ru", "Русский", "Russian"),
        AppLanguage("zh-CN", "简体中文", "Simplified Chinese"),
        AppLanguage("id", "Bahasa Indonesia", "Indonesian"),
        AppLanguage("pt-BR", "Português (Brasil)", "Portuguese (Brazil)"),
        AppLanguage("tr", "Türkçe", "Turkish"),
        AppLanguage("vi", "Tiếng Việt", "Vietnamese"),
        AppLanguage("th", "ไทย", "Thai"),
        AppLanguage("ar", "العربية", "Arabic"),
        AppLanguage("zh-TW", "繁體中文", "Traditional Chinese"),
        AppLanguage("de", "Deutsch", "German"),
        AppLanguage("fr", "Français", "French"),
        AppLanguage("it", "Italiano", "Italian"),
        AppLanguage("pl", "Polski", "Polish"),
        AppLanguage("uk", "Українська", "Ukrainian"),
        AppLanguage("ja", "日本語", "Japanese"),
        AppLanguage("ko", "한국어", "Korean"),
        AppLanguage("hi", "हिन्दी", "Hindi")
    )

    fun getSelectedLanguageTag(context: Context): String {
        val prefs = context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE, "").orEmpty()
    }

    fun applyLanguage(context: Context, tag: String) {
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, tag)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val lm = context.getSystemService(LocaleManager::class.java)
                if (lm != null) {
                    lm.applicationLocales = if (tag.isBlank()) {
                        LocaleList.getEmptyLocaleList()
                    } else {
                        LocaleList.forLanguageTags(tag)
                    }
                }
            }
        }
    }

    fun wrapContext(base: Context): Context {
        val tag = getSelectedLanguageTag(base)
        if (tag.isBlank()) return base

        val locale = resolveLocale(tag)
        Locale.setDefault(locale)

        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun findLanguage(tag: String): AppLanguage? =
        SUPPORTED_LANGUAGES.firstOrNull { it.tag.equals(tag, ignoreCase = true) }

    private fun resolveLocale(tag: String): Locale {
        return when (tag) {
            "id", "in" -> if (Build.VERSION.SDK_INT >= 35) {
                Locale.forLanguageTag("id")
            } else {
                @Suppress("DEPRECATION")
                Locale("in")
            }

            else -> Locale.forLanguageTag(tag)
        }
    }
}
