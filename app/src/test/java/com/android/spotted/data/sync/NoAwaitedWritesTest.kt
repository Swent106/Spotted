// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sync

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guard for #621: a repository that waits for the server to confirm a Firestore write
 * (`Tasks.await(doc.set(...))`, `doc.update(...).await()`) never returns offline, and its screen
 * stays on "Saving…". Writes go through [startWrite] instead.
 *
 * Reads the sources of `data/` and fails on any function that waits on a write, except those in
 * [ALLOWED], which still need the server for a reason given there. When one of them is fixed, the
 * test asks to remove it from the list, so the list never grows stale.
 */
class NoAwaitedWritesTest {

  @Test
  fun noRepository_waitsForTheServerOnAWrite() {
    val found = awaitedWritesIn(dataSources())

    val unexpected = found - ALLOWED.keys
    assertTrue(
        "These functions wait for the server on a write, so they hang offline: $unexpected. " +
            "Use startWrite (data/sync/FirestoreWrites.kt), or add them to ALLOWED with the reason.",
        unexpected.isEmpty(),
    )
    val stale = ALLOWED.keys - found
    assertTrue("No longer waiting on a write, remove from ALLOWED: $stale", stale.isEmpty())
  }

  @Test
  fun theGuardReadsTheRepositoriesOfIssue621() {
    // If the sources moved, the guard would pass on nothing
    val names = dataSources().keys
    listOf(
            "PetRepositoryFirestore.kt",
            "UserRepositoryFirestore.kt",
            "NotificationPreferencesRepositoryFirestore.kt",
            "SightingRepositoryFirestore.kt",
            "ReportRepositoryFirestore.kt",
            "BlockRepositoryFirestore.kt",
            "PhotoRepositoryFirestore.kt",
        )
        .forEach { assertTrue("$it not found in $DATA_DIR", it in names) }
  }

  // The detector itself: if it missed these, the guard above would prove nothing

  @Test
  fun detects_tasksAwait_onASetUpdateOrDelete() {
    val source =
        """
        class Repo {
          suspend fun add() = Tasks.await(pets.document(id).set(PetDocument.from(pet)))
          suspend fun edit() {
            Tasks.await(
                profile.set(
                    document.also { it.createdAt = createdAt },
                    SetOptions.merge(),
                )
            )
          }
          suspend fun remove() { Tasks.await(doc.delete()) }
          suspend fun send() { Tasks.await(batch.commit()) }
        }
        """
            .trimIndent()

    assertEquals(
        setOf("A.kt#add", "A.kt#edit", "A.kt#remove", "A.kt#send"),
        awaitedWritesIn(mapOf("A.kt" to source)),
    )
  }

  @Test
  fun detects_theAwaitExtension_evenOnTheNextLine() {
    val source =
        """
        suspend fun save() { users.document(uid).update(FIELD, map).await() }
        private suspend fun <T> DocumentReference.store(value: T) {
          set(value)
              .await()
        }
        """
            .trimIndent()

    assertEquals(setOf("A.kt#save", "A.kt#store"), awaitedWritesIn(mapOf("A.kt" to source)))
  }

  @Test
  fun ignores_reads_startedWrites_andComments() {
    val source =
        """
        suspend fun read() = Tasks.await(pets.document(id).get())
        suspend fun query() = pets.whereEqualTo("a", 1).get().await()
        suspend fun save() = startWrite(rejections, pets.document(id)) { it.set(pet) }
        suspend fun send() = writeAndWaitBriefly(rejections, doc) { it.set(sighting) }
        // Tasks.await(pets.document(id).set(pet)) is what #621 removed
        /* doc.update(x).await() */
        """
            .trimIndent()

    assertEquals(emptySet<String>(), awaitedWritesIn(mapOf("A.kt" to source)))
  }

  private companion object {
    const val DATA_DIR = "src/main/java/com/android/spotted/data"

    /** Functions that may still wait on a write, as `File.kt#function`, with the reason. */
    val ALLOWED =
        mapOf(
            "PetRepositoryFirestore.kt#deletePet" to
                "reads the pet, then deletes it and its photos, needs the network: #622",
            "UserRepositoryFirestore.kt#deleteUser" to "account deletion needs the network: #622",
            "AlertRepositoryFirestore.kt#deleteAlertsByOwner" to "account deletion: #622",
            "PetTagRepositoryFirestore.kt#linkTag" to
                "a transaction, tag linking needs the network: #622",
            "PetTagRepositoryFirestore.kt#setVisibleContacts" to "tag settings: #622",
            "PetTagRepositoryFirestore.kt#unlinkTag" to "tag linking needs the network: #622",
            "AuthRepositoryFirebase.kt#deleteAccount" to "Firebase Auth, not a Firestore write",
            "PhotoRepositoryFirebaseStorage.kt#delete" to "Storage, not Firestore: #626",
        )

    val WRITES = setOf("set", "update", "delete", "commit")

    /** The `.kt` files of `data/`, by file name. Tests run from the module folder. */
    fun dataSources(): Map<String, String> =
        File(DATA_DIR)
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .associate { it.name to it.readText() }

    /** `File.kt#function` for each function of [sources] that waits on a Firestore write. */
    fun awaitedWritesIn(sources: Map<String, String>): Set<String> =
        sources.flatMapTo(mutableSetOf()) { (file, source) ->
          val code = withoutComments(source)
          awaitedWriteOffsets(code).map { "$file#${enclosingFunction(code, it)}" }
        }

    fun withoutComments(source: String): String =
        source
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            // Not `//` inside a string such as "firestore://photos"
            .replace(Regex("""(?m)^\s*//.*$"""), "")

    /** Where `Tasks.await(` wraps a write, or `.await()` follows one. */
    fun awaitedWriteOffsets(code: String): List<Int> {
      val wrapped =
          Regex("""Tasks\.await\(""").findAll(code).mapNotNull { match ->
            val argument =
                code.substring(match.range.last + 1, closingParen(code, match.range.last))
            match.range.first.takeIf { WRITES.any { name -> ".$name(" in argument } }
          }
      val chained =
          Regex("""\.\s*await\(\)""").findAll(code).mapNotNull { match ->
            match.range.first.takeIf { calledBefore(code, match.range.first) in WRITES }
          }
      return (wrapped + chained).toList()
    }

    /** Index of the `)` closing the `(` at [open], or the end of [code]. */
    fun closingParen(code: String, open: Int): Int {
      var depth = 0
      for (i in open until code.length) {
        when (code[i]) {
          '(' -> depth++
          ')' -> if (--depth == 0) return i
        }
      }
      return code.length
    }

    /** Name of the call that ends just before [end], e.g. `set` for `doc.set(x)` + `.await()`. */
    fun calledBefore(code: String, end: Int): String? {
      var i = end - 1
      while (i >= 0 && code[i].isWhitespace()) i--
      if (i < 0 || code[i] != ')') return null
      var depth = 0
      while (i >= 0) {
        when (code[i]) {
          ')' -> depth++
          '(' -> if (--depth == 0) break
        }
        i--
      }
      return Regex("""(\w+)\s*$""").find(code.substring(0, maxOf(i, 0)))?.groupValues?.get(1)
    }

    fun enclosingFunction(code: String, offset: Int): String =
        Regex("""\bfun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+)\s*\(""")
            .findAll(code.substring(0, offset))
            .lastOrNull()
            ?.groupValues
            ?.get(1) ?: "?"
  }
}
