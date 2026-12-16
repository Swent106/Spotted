// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every text the user sees comes from strings.xml, so the app can be translated (#690). This reads
 * the screens under ui/ and fails on a text written in the Kotlin code.
 *
 * It finds a quoted text with at least one letter, outside `${...}`, in `Text("...")`, in a text
 * parameter (`title = "..."`, `contentDescription = "..."`...) or after `->`. It skips lines with a
 * test tag or a log, and ids such as "home_tab". A sentence built elsewhere and passed along, e.g.
 * `Pill("Lost $time")`, is not found: those are checked in review.
 */
class HardcodedTextTest {

  @Test
  fun screens_haveNoHardcodedText() {
    val found =
        uiSources()
            .filterKeys { it !in NOT_MIGRATED_YET }
            .mapValues { (_, source) -> hardcodedTexts(source) }
            .filterValues { it.isNotEmpty() }

    assertEquals("Move these texts to strings.xml", emptyMap<String, List<String>>(), found)
  }

  @Test
  fun notMigratedYet_onlyListsFilesThatStillHaveText() {
    val sources = uiSources()
    val done = NOT_MIGRATED_YET.filter { hardcodedTexts(sources[it].orEmpty()).isEmpty() }

    assertEquals("Remove these files from NOT_MIGRATED_YET", emptyList<String>(), done)
  }

  @Test
  fun hardcodedTexts_findsTextsShownToTheUser() {
    assertEquals(listOf("Hello"), hardcodedTexts("""Text("Hello")"""))
    assertEquals(listOf("Hi \$name"), hardcodedTexts("""Text(text = "Hi ${'$'}name", style = s)"""))
    assertEquals(listOf("Close"), hardcodedTexts("""contentDescription = "Close","""))
    assertEquals(listOf("Lost"), hardcodedTexts("""Status.LOST -> "Lost""""))
  }

  @Test
  fun hardcodedTexts_ignoresWhatIsNotShownToTheUser() {
    val source =
        """
        Text(stringResource(R.string.retry))
        Text("✕")
        Text("${'$'}{page + 1} / ${'$'}{count}")
        Modifier.testTag("home_title")
        Log.d(TAG, "Loaded the alerts")
        Tab.HOME -> "home_tab"
        else -> error("No label")
        """
    assertTrue(hardcodedTexts(source).toString(), hardcodedTexts(source).isEmpty())
  }

  private fun uiSources(): Map<String, String> =
      UI_DIR.walk()
          .filter { it.extension == "kt" }
          .associate { it.relativeTo(UI_DIR).invariantSeparatorsPath to it.readText() }
          .also { assertTrue("No screens found in $UI_DIR", it.isNotEmpty()) }

  private companion object {
    // Unit tests run from the app module
    val UI_DIR = File("src/main/java/com/android/spotted/ui")

    /**
     * Screens still to migrate in the next pull requests of #690. Remove each one once it's done.
     */
    val NOT_MIGRATED_YET =
        setOf(
            "alertdetail/AlertDetailScreen.kt",
            "myalert/FoundFormScreen.kt",
            "myalert/MyAlertScreen.kt",
            "myalert/PetHomeCelebration.kt",
            "profile/HelperProfileScreen.kt",
            "report/ReportMissingScreen.kt",
            "scantag/ScanTagScreen.kt",
            "sighting/ReportSightingScreen.kt",
            "thanks/ThanksScreen.kt",
        )

    private const val LITERAL = "\"((?:[^\"\\\\\\n]|\\\\.)*)\""
    private val PLACES =
        listOf(
            Regex("""\bText\(\s*$LITERAL"""),
            Regex(
                """\b(?:text|title|label|hint|placeholder|subtitle|message|contentDescription|""" +
                    """description|onClickLabel|confirmText|dismissText)\s*=\s*$LITERAL"""
            ),
            Regex("""->\s*$LITERAL"""),
        )
    private val TEMPLATE = Regex("""\$\{[^}]*}|\$\w+""")
    private val LETTER = Regex("""\p{L}""")
    private val ID = Regex("""[a-z][A-Za-z0-9]*_[A-Za-z0-9_]*""")

    /** The texts shown to the user that [source] writes in the code. */
    fun hardcodedTexts(source: String): List<String> =
        source
            .lines()
            .filterNot { "testTag" in it || "Log." in it }
            .flatMap { line -> PLACES.flatMap { it.findAll(line).map { m -> m.groupValues[1] } } }
            .filter { LETTER.containsMatchIn(it.replace(TEMPLATE, "")) && !ID.matches(it) }
  }
}
