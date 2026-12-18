// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.sitting

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.fakes.FakeSitRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fake follows the same rules as the Firestore repository and its security rules. */
class FakeSitRepositoryTest {
  private val repository = FakeSitRepository()

  private fun request(id: String, createdAtMillis: Long = 1L, ownerId: String = OWNER) =
      SitRequest(
          id = id,
          ownerId = ownerId,
          petId = "pet-$id",
          petName = "Milo",
          petSpecies = Species.CAT,
          fromMillis = 10L,
          toMillis = 20L,
          area = "Ouchy, Lausanne",
          location = Location(46.5, 6.6),
          createdAtMillis = createdAtMillis,
      )

  private fun offer(requestId: String, sitterId: String = SITTER, createdAtMillis: Long = 5L) =
      SitOffer(requestId, sitterId, "Sam", "Happy to help", "sam@example.com", createdAtMillis)

  @Test
  fun ids_areNew() {
    assertTrue(repository.getNewId() != repository.getNewId())
  }

  @Test
  fun openRequests_newestFirst_andWithoutTheClosedOnes() = runTest {
    repository.createRequest(request("old", createdAtMillis = 1L)).getOrThrow()
    repository.createRequest(request("new", createdAtMillis = 2L)).getOrThrow()
    repository.createRequest(request("gone", createdAtMillis = 3L)).getOrThrow()
    repository.cancel("gone").getOrThrow()

    assertEquals(listOf("new", "old"), repository.getOpenRequests().getOrThrow().map { it.id })
    assertEquals(3, repository.getRequestsByOwner(OWNER).getOrThrow().size)
    assertTrue(repository.getRequestsByOwner("someone-else").getOrThrow().isEmpty())
  }

  @Test
  fun aRequest_mustBeOpenAndEndAfterItStarts() = runTest {
    assertTrue(repository.createRequest(request("r").copy(toMillis = 10L)).isFailure)
    assertTrue(repository.createRequest(request("r").copy(status = SitStatus.ACCEPTED)).isFailure)
    assertNull(repository.getRequest("r").getOrThrow())
  }

  @Test
  fun aSitter_offersOnce_andNotOnTheirOwnRequest() = runTest {
    repository.createRequest(request("r")).getOrThrow()

    repository.offer(offer("r")).getOrThrow()

    assertTrue(repository.hasOffered("r", SITTER).getOrThrow())
    assertTrue(repository.offer(offer("r")).exceptionOrNull() is AlreadyOfferedException)
    assertTrue(repository.offer(offer("r", sitterId = OWNER)).isFailure)
    assertFalse(repository.hasOffered("r", OWNER).getOrThrow())
  }

  @Test
  fun offers_oldestFirst() = runTest {
    repository.createRequest(request("r")).getOrThrow()
    repository.offer(offer("r", sitterId = "late", createdAtMillis = 9L)).getOrThrow()
    repository.offer(offer("r", sitterId = "early", createdAtMillis = 3L)).getOrThrow()

    assertEquals(
        listOf("early", "late"),
        repository.getOffers("r").getOrThrow().map { it.sitterId },
    )
  }

  @Test
  fun accept_onlySomeoneWhoOffered_onAnOpenRequest() = runTest {
    repository.createRequest(request("r")).getOrThrow()
    repository.offer(offer("r")).getOrThrow()

    assertTrue(repository.accept("r", "stranger").isFailure)
    repository.accept("r", SITTER).getOrThrow()

    val accepted = repository.getRequest("r").getOrThrow()
    assertEquals(SitStatus.ACCEPTED, accepted?.status)
    assertEquals(SITTER, accepted?.sitterId)
    assertTrue(repository.accept("r", SITTER).isFailure)
    assertTrue(repository.offer(offer("r", sitterId = "late")).isFailure)
  }

  @Test
  fun failure_failsEveryCall() = runTest {
    repository.failure = IllegalStateException("offline")

    assertTrue(repository.createRequest(request("r")).isFailure)
    assertTrue(repository.getOpenRequests().isFailure)
    assertTrue(repository.cancel("r").isFailure)
  }

  private companion object {
    const val OWNER = "owner-1"
    const val SITTER = "sitter-1"
  }
}
