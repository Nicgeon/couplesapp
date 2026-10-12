package de.nicgeon.couplesapp

import de.nicgeon.couplesapp.core.i18n.AppLocale
import java.io.File
import java.util.Locale

/** Liefert die deutschen Texte aus res/values-de/strings.xml, damit Tests `t()` ohne Android-Kontext nutzen können. */
object TestStrings : AppLocale.TestResolver {
    private val strings = HashMap<String, String>()
    private val plurals = HashMap<String, Map<String, String>>()
    private val stringIds: Map<Int, String> by lazy { ids(R.string::class.java) }
    private val pluralIds: Map<Int, String> by lazy { ids(R.plurals::class.java) }

    private fun ids(cls: Class<*>): Map<Int, String> = cls.fields.associate { (it.get(null) as Int) to it.name }

    private fun unescape(s: String): String = s
        .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        .replace("\\n", "\n").replace("\\'", "'").replace("\\\"", "\"").replace("\\\\", "\\")

    fun install() {
        if (strings.isEmpty()) {
            val dir = listOf("src/main/res/values-de/strings.xml", "app/src/main/res/values-de/strings.xml").map(::File).first { it.exists() }
            val xml = dir.readText()
            Regex("<string name=\"(\\w+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { strings[it.groupValues[1]] = unescape(it.groupValues[2]) }
            Regex("<plurals name=\"(\\w+)\">(.*?)</plurals>", RegexOption.DOT_MATCHES_ALL).findAll(xml).forEach { p ->
                plurals[p.groupValues[1]] = Regex("<item quantity=\"(\\w+)\">(.*?)</item>").findAll(p.groupValues[2]).associate { it.groupValues[1] to unescape(it.groupValues[2]) }
            }
        }
        AppLocale.testResolver = this
    }

    private fun fmt(text: String, args: Array<out Any?>) =
        if (args.isEmpty()) text else String.format(Locale.GERMAN, text, *Array(args.size) { args[it] ?: "" })

    override fun string(id: Int, args: Array<out Any?>): String = fmt(strings.getValue(stringIds.getValue(id)), args)

    override fun plural(id: Int, count: Int, args: Array<out Any?>): String {
        val forms = plurals.getValue(pluralIds.getValue(id))
        return fmt(forms[if (count == 1) "one" else "other"] ?: forms.getValue("other"), arrayOf<Any?>(count, *args))
    }
}
