package de.nicgeon.couplesapp.core.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Sprache der App. Unterstützt sind [SUPPORTED] (Deutsch, Englisch); eine weitere Sprache braucht nur eine neue
 * `values-xx/strings.xml`, einen Eintrag hier und in `res/xml/locales_config.xml`.
 *
 * Die Wahl liegt in einer SharedPreferences-Datei, weil sie synchron vor dem ersten Bild gebraucht wird
 * (`attachBaseContext`). „system“ folgt der Gerätesprache (und der App-Sprache aus den Android-Einstellungen ab Android 13).
 * Texte aus dem Code (Meldungen, Worker, Widget) holen sich ihre Sprache über [t]; Bildschirme werden beim Wechsel neu erzeugt.
 */
object AppLocale {
    const val SYSTEM = "system"
    val SUPPORTED = listOf("de", "en")

    private const val PREFS = "app_locale"
    private const val KEY = "language"

    @Volatile private var tag: String = SYSTEM
    @Volatile private var appContext: Context? = null

    /** Nur für Unit-Tests ohne Android-Kontext: liefert Texte direkt aus den Quelldateien. */
    interface TestResolver {
        fun string(id: Int, args: Array<out Any?>): String
        fun plural(id: Int, count: Int, args: Array<out Any?>): String
    }
    @Volatile var testResolver: TestResolver? = null
    @Volatile private var cached: Context? = null

    /** Beim Start der App: gespeicherte Wahl lesen und den Anwendungs-Kontext merken. */
    fun init(base: Context) {
        val stored = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM
        tag = if (stored in SUPPORTED) stored else SYSTEM
        appContext = base.applicationContext ?: base
        cached = null
    }

    /** Gewählte Sprache: "system", "de" oder "en". */
    fun selected(): String = tag

    fun setLanguage(context: Context, language: String) {
        val value = if (language in SUPPORTED) language else SYSTEM
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, value).apply()
        tag = value
        cached = null
    }

    /** Kontext mit der gewählten Sprache (für Activities in `attachBaseContext`). Bei „system“ unverändert. */
    fun wrap(base: Context): Context {
        if (tag == SYSTEM) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    /** Anwendungs-Kontext in der gewählten Sprache. */
    fun localized(): Context {
        cached?.let { return it }
        val base = appContext ?: error("AppLocale.init wurde nicht aufgerufen")
        return wrap(base).also { cached = it }
    }

    /** Sprachcode für Datumsformate und für den Server (`Accept-Language`): immer "de" oder "en". */
    fun language(): String {
        val code = if (tag != SYSTEM) tag else (appContext?.resources?.configuration?.locales?.get(0) ?: Locale.getDefault()).language
        return if (code in SUPPORTED) code else "en"
    }

    fun locale(): Locale = Locale.forLanguageTag(language())
}

/** Text aus den Ressourcen in der gewählten Sprache, auch außerhalb von Compose (Meldungen, Worker, Widget). */
fun t(@StringRes id: Int, vararg args: Any?): String {
    AppLocale.testResolver?.let { return it.string(id, args) }
    val ctx = AppLocale.localized()
    return if (args.isEmpty()) ctx.getString(id) else ctx.getString(id, *Array(args.size) { args[it] ?: "" })
}

/** Mehrzahlform (z. B. „1 Tag“ / „2 Tage“) in der gewählten Sprache; die Zahl ist automatisch das erste Argument. */
fun tPlural(@PluralsRes id: Int, count: Int, vararg args: Any?): String {
    AppLocale.testResolver?.let { return it.plural(id, count, args) }
    val ctx = AppLocale.localized()
    return ctx.resources.getQuantityString(id, count, count, *Array(args.size) { args[it] ?: "" })
}
