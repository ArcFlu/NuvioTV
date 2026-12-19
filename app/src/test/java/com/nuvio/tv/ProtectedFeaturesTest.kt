package com.nuvio.tv

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Fails when a feature listed in src/test/resources/protected-features.txt disappears from the source.
 * Those are features the owner explicitly asked to keep; a rebase or cleanup must not drop them silently.
 */
class ProtectedFeaturesTest {
    @Test
    fun `every protected feature is still in the source`() {
        val list = javaClass.classLoader!!.getResource("protected-features.txt")
        assertTrue("protected-features.txt missing from test resources", list != null)
        val entries = list!!.readText().lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line -> line.split(" || ").also { assertTrue("bad line: $line", it.size == 3) } }
            .toList()
        assertTrue("protected feature list is empty", entries.isNotEmpty())
        val missing = entries.mapNotNull { (name, path, regex) ->
            val file = File(path)
            when {
                !file.exists() -> "$name: file $path not found (cwd ${File(".").absolutePath})"
                !Regex(regex).containsMatchIn(file.readText()) -> "$name: pattern not found in $path"
                else -> null
            }
        }
        if (missing.isNotEmpty()) {
            fail("Protected features removed or changed (restore them, or get the owner's OK and edit the list):\n" + missing.joinToString("\n"))
        }
    }
}
