package dte.masteriot.accessiblebus.core.text

import dte.masteriot.accessiblebus.R
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Renders a [UiText] with the English strings.xml, as the screen would, so the tests read the same
 * sentences the user sees and also check the formats of the resources.
 */
fun UiText.en(): String = when (this) {
    is UiText.Raw -> value
    is UiText.Res -> String.format(
        Locale.US,
        EnglishStrings.byId(id),
        *args.map { if (it is UiText) it.en() else it }.toTypedArray(),
    )
}

private object EnglishStrings {
    private val byName: Map<String, String> by lazy {
        val file = listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml")
            .map(::File)
            .first { it.exists() }
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        (0 until nodes.length).associate { i ->
            val e = nodes.item(i) as Element
            e.getAttribute("name") to e.textContent.replace("\\'", "'").replace("\\\"", "\"")
        }
    }

    private val names: Map<Int, String> by lazy {
        R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }

    fun byId(id: Int): String = byName.getValue(names.getValue(id))
}
