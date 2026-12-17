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
 * parameter (`title = "..."`, `contentDescription = "..."`...), after `->` or in a branch of `if
 * (..) "..." else "..."`, also when ktfmt puts it on the next line. It skips test tags, logs and
 * ids such as "home_tab". A sentence built elsewhere and passed along, e.g. `Pill("Lost $time")`,
 * is not found: those are checked in review.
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
  fun hardcodedTexts_findsTextsTheWayKtfmtWritesThem() {
    // ktfmt puts the text on its own line
    assertEquals(listOf("Hello"), hardcodedTexts("Text(\n    \"Hello\",\n    style = s,\n)"))
    assertEquals(listOf("Close"), hardcodedTexts("contentDescription =\n    \"Close\""))
    // A test tag on the same line doesn't hide the text
    assertEquals(listOf("Close"), hardcodedTexts("""Text("Close", Modifier.testTag("x_close"))"""))
    // Both branches of an if
    assertEquals(listOf("Lost", "Found"), hardcodedTexts("""Text(if (a) "Lost" else "Found")"""))
    assertEquals(
        listOf("Yes", "No"),
        hardcodedTexts("""text = if (isOn(a)) "Yes" else "No""""),
    )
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
        /** Shows "Lost" else "Found". */
        val url = "https://example.com" // Text("Not code")
        format(if (is24Hour) "HH:mm" else "h:mm a")
        else "${'$'}{format("d MMM")}, ${'$'}time"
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
            "sighting/ReportSightingViewModel.kt",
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
            // The branches of `if (..) "..." else "..."`; the condition may hold one level of ()
            Regex("""\bif\s*\((?:[^()]|\([^()]*\))*\)\s*$LITERAL"""),
            Regex("""\belse\s+$LITERAL"""),
        )
    private val TEST_TAG = Regex("""testTag\(\s*$LITERAL\s*\)""")
    /** A comment, or a text that may hold `//` and so must be skipped whole. */
    private val COMMENT_OR_LITERAL = Regex("""//[^\n]*|/\*[\s\S]*?\*/|$LITERAL""")
    // `${format("d MMM")}` is cut at its inner quote: `${format(` is then left unclosed
    private val TEMPLATE = Regex("""\$\{[^}]*(?:}|$)|\$\w+""")
    /** A date format such as "HH:mm", "h:mm a" or "d MMM", not a text. */
    private val DATE_PATTERN = Regex("""[yMdHhmsaE]+(?:[ :.,/-]+[yMdHhmsaE]+)*""")
    private val LETTER = Regex("""\p{L}""")
    private val ID = Regex("""[a-z][A-Za-z0-9]*_[A-Za-z0-9_]*""")

    /** The texts shown to the user that [source] writes in the code. */
    fun hardcodedTexts(source: String): List<String> {
      // The whole file at once, so that `\s*` also matches a line break
      val code =
          source
              .replace(COMMENT_OR_LITERAL) { if (it.value.startsWith("/")) "" else it.value }
              .lines()
              .filterNot { "Log." in it }
              .joinToString("\n")
              .replace(TEST_TAG, "testTag()")
      return PLACES.flatMap { place ->
            place.findAll(code).map { it.range.first to it.groupValues[1] }
          }
          .sortedBy { it.first }
          .map { it.second }
          .filter {
            LETTER.containsMatchIn(it.replace(TEMPLATE, "")) &&
                !ID.matches(it) &&
                !DATE_PATTERN.matches(it)
          }
    }
  }
}
