package dev.rlce.kloca

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The generated translation table stays within the JVM's 64 KB method limit however many texts there are. */
class TranslationResourcesClassTest {
    private fun translations(count: Int, vararg languages: String): YamlProcessor.ProcessedTranslations {
        val entries = languages.flatMap { lang -> (0 until count).map { YamlProcessor.TranslationEntry("section.key$it", "$lang text $it", lang) } }
        return YamlProcessor.ProcessedTranslations(entries, languages.toSet(), entries.map { it.key }.toSet())
    }

    @Test
    fun largeTablesAreSplitIntoSmallFunctions() {
        val source = YamlProcessor().generateTranslationResourcesClass(translations(2000, "en", "pt-PT", "es"), "michi", "en")
        assertTrue("object MichiTranslations : KlocaTranslationResources" in source)
        assertTrue("override val translations: Map<String, Map<String, String>> by lazy" in source)
        assertTrue("\"en\" to language0()" in source && "\"es\" to language1()" in source && "\"pt-PT\" to language2()" in source)
        // Every entry is there once per language, and no function holds more than 300 of them.
        assertEquals(6000, Regex("""^\s*map\[""", RegexOption.MULTILINE).findAll(source).count())
        val bodies = Regex("""private fun language\d+Part\d+\(map: MutableMap<String, String>\) \{\n(.*?)\n    }""", RegexOption.DOT_MATCHES_ALL).findAll(source).toList()
        assertEquals(3 * 7, bodies.size)
        assertTrue(bodies.all { it.groupValues[1].lines().size <= 300 })
    }

    @Test
    fun valuesAreEscapedAndEmptyLanguagesStillCompile() {
        val entries = listOf(YamlProcessor.TranslationEntry("price", "Costs \$5 \"now\"\nok", "en"))
        val source = YamlProcessor().generateTranslationResourcesClass(YamlProcessor.ProcessedTranslations(entries, setOf("en", "es"), setOf("price")), "", "en")
        assertTrue("object Translations : KlocaTranslationResources" in source)
        assertTrue("""map["price"] = "Costs \${'$'}5 \"now\"\nok"""" in source)
        assertTrue("private fun language1(): Map<String, String> = LinkedHashMap<String, String>(0).apply {\n    }" in source)
    }
}
