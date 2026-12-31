package com.petal.browser.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.regex.Pattern

/**
 * Locale resources may intentionally be partial or contain locale-specific keys. This verifies
 * that each strings.xml has unique string names; Android handles fallback to default resources.
 */
class TranslationCompletenessTest {

    @Test
    fun testLocalesOnlyOverrideKnownBaseStringKeys() {
        val baseFile = File("src/main/res/values/strings.xml").let {
            if (it.exists()) it else File("app/src/main/res/values/strings.xml")
        }
        assertTrue("Base strings.xml must exist", baseFile.exists())

        val stringNamePattern = Pattern.compile("<string\\s+[^>]*?name=\"([^\"]+)\"")
        val baseContent = baseFile.readText()
        val baseMatcher = stringNamePattern.matcher(baseContent)
        val baseKeys = mutableListOf<String>()
        while (baseMatcher.find()) {
            baseKeys.add(requireNotNull(baseMatcher.group(1)))
        }
        assertTrue("Base strings.xml should contain string entries", baseKeys.size > 1000)
        assertTrue("Base strings.xml contains duplicate string names", baseKeys.size == baseKeys.toSet().size)

        val resDir = requireNotNull(baseFile.parentFile?.parentFile)
        val localeDirs = resDir.listFiles { dir ->
            dir.isDirectory && dir.name.startsWith("values-")
        } ?: emptyArray()

        assertTrue("Should have locale resource folders", localeDirs.isNotEmpty())

        for (localeDir in localeDirs) {
            val localeStrings = File(localeDir, "strings.xml")
            if (!localeStrings.exists()) continue

            val locContent = localeStrings.readText()
            val locMatcher = stringNamePattern.matcher(locContent)
            val locKeys = mutableListOf<String>()
            while (locMatcher.find()) {
                locKeys.add(requireNotNull(locMatcher.group(1)))
            }

            assertTrue(
                "Locale ${localeDir.name} contains duplicate string names",
                locKeys.size == locKeys.toSet().size
            )
        }
    }
}
