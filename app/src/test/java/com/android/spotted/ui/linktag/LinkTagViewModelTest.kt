// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.linktag

import androidx.lifecycle.viewModelScope
import com.android.spotted.R
import com.android.spotted.model.Pet.Pet
import com.android.spotted.model.Pet.PetRepositoryLocal
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.fakes.FakeNetworkMonitor
import com.android.spotted.model.fakes.FakePetTagRepository
import com.android.spotted.model.fakes.FakeTagWriter
import com.android.spotted.model.tag.PetTag
import com.android.spotted.model.tag.PetTagRepository
import com.android.spotted.model.tag.TagAlreadyLinkedException
import com.android.spotted.model.tag.TagWriteError
import com.android.spotted.model.tag.TagWriteOutcome
import com.android.spotted.model.tag.TagWriter
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LinkTagViewModelTest {
  private val testDispatcher = StandardTestDispatcher()
  private val auth = FakeAuthRepository()
  private val users = CountingUserRepository(FakeUserRepository())
  private val pets = PetRepositoryLocal()
  private val writer = FakeTagWriter()
  private lateinit var ownerId: String
  private lateinit var tags: FakePetTagRepository

  private val owner
    get() =
        UserProfile(
            uid = ownerId,
            name = "Alice",
            phone = "+41 79 000 00 00",
            email = "alice@example.com",
            homeArea = "Rue du Lac 1, Lausanne",
        )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
    runTest { signInWithAPetAndProfile() }
  }

  private suspend fun signInWithAPetAndProfile() {
    ownerId = auth.signInWithGoogle("token").getOrThrow().uid
    users.saveUser(owner)
    pets.addPet(Pet(id = PET_ID, ownerId = ownerId, name = "Rex", species = Species.DOG))
    tags = FakePetTagRepository(ownerId = ownerId, ownerProfile = owner)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun TestScope.loadedViewModel(
      tagRepository: PetTagRepository = tags,
      petId: String = PET_ID,
      network: FakeNetworkMonitor? = null,
  ): LinkTagViewModel {
    val viewModel = LinkTagViewModel(petId, tagRepository, pets, users, auth, network)
    advanceUntilIdle()
    return viewModel
  }

  private fun TestScope.linkWith(viewModel: LinkTagViewModel, tagWriter: TagWriter = writer) {
    viewModel.start(tagWriter)
    advanceUntilIdle()
  }

  /** How [FakePetTagRepository.writes] records a call to `linkTag` for [PET_ID]. */
  private fun linkCall(tagId: String, showPhone: Boolean = true, showEmail: Boolean = true) =
      "linkTag($tagId, $PET_ID, showPhone=$showPhone, showEmail=$showEmail)"

  private fun LinkTagViewModel.assertErrorWith(message: Int) {
    assertEquals(LinkTagStep.Error, uiState.value.step)
    assertEquals(message, uiState.value.errorMessage)
    assertTrue(uiState.value.canStart)
  }

  @Test
  fun loadsThePetNameAndCanStart() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()

        assertEquals("Rex", viewModel.uiState.value.petName)
        assertEquals(LinkTagStep.Idle, viewModel.uiState.value.step)
        assertTrue(viewModel.uiState.value.canStart)
      }

  @Test
  fun offlineCannotStartSaysWhyAndWritesNothingOnTheTag() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(network = FakeNetworkMonitor(online = false))

        assertEquals("Rex", viewModel.uiState.value.petName)
        assertFalse(viewModel.uiState.value.canStart)
        assertEquals(R.string.link_tag_offline, viewModel.uiState.value.offlineReason)

        linkWith(viewModel)

        assertEquals(LinkTagStep.Idle, viewModel.uiState.value.step)
        assertTrue(writer.writtenIds.isEmpty())
        assertTrue(tags.linkedTags.isEmpty())
      }

  @Test
  fun backOnlineLinksTheTagWithoutANewViewModel() =
      runTest(testDispatcher) {
        val network = FakeNetworkMonitor(online = false)
        val viewModel = loadedViewModel(network = network)

        network.online = true
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canStart)
        assertNull(viewModel.uiState.value.offlineReason)
        linkWith(viewModel)

        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
        assertEquals(PET_ID, tags.linkedTags.single().petId)
      }

  @Test
  fun offlineAfterAnErrorCannotRetryAndSaysWhy_butNotOnceLinked() =
      runTest(testDispatcher) {
        val network = FakeNetworkMonitor(online = true)
        val viewModel = loadedViewModel(network = network)
        tags.failure = IllegalStateException("refused")
        linkWith(viewModel)
        assertEquals(LinkTagStep.Error, viewModel.uiState.value.step)

        network.online = false
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canStart)
        assertEquals(R.string.link_tag_offline, viewModel.uiState.value.offlineReason)

        // A linked tag needs nothing more: no reason is shown
        network.online = true
        tags.failure = null
        advanceUntilIdle()
        linkWith(viewModel)
        network.online = false
        advanceUntilIdle()
        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.offlineReason)
      }

  @Test
  fun connectionLostBeforeTheTagIsSavedSaysSoAndCannotRetryOffline() =
      runTest(testDispatcher) {
        val network = FakeNetworkMonitor(online = true)
        val viewModel = loadedViewModel(network = network)
        // Offline, the link transaction can't reach the server
        tags.failure = IllegalStateException("unavailable")

        viewModel.start(writer)
        network.online = false
        advanceUntilIdle()

        assertEquals(LinkTagStep.Error, viewModel.uiState.value.step)
        assertEquals(R.string.link_tag_offline_error, viewModel.uiState.value.errorMessage)
        assertTrue(tags.linkedTags.isEmpty())
        // One try, no second write or undo waiting for the server
        assertEquals(listOf(linkCall(writer.writtenIds.single())), tags.writes)
        assertFalse(viewModel.uiState.value.canStart)
        assertEquals(R.string.link_tag_offline, viewModel.uiState.value.offlineReason)
      }

  @Test
  fun sameFailureOnlineKeepsTheSaveError() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(network = FakeNetworkMonitor(online = true))
        tags.failure = IllegalStateException("refused")

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_save_error)
      }

  @Test
  fun petThatCannotBeLoadedShowsAnErrorAndCannotStart() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel(petId = "missing")

        assertEquals(LinkTagStep.Error, viewModel.uiState.value.step)
        assertEquals(R.string.link_tag_load_error, viewModel.uiState.value.errorMessage)
        assertFalse(viewModel.uiState.value.canStart)
        viewModel.start(writer)
        advanceUntilIdle()
        assertTrue(writer.writtenIds.isEmpty())
      }

  @Test
  fun successfulScanLinksTheTagWithTheChosenContacts() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()
        viewModel.onShowEmailChanged(false)

        linkWith(viewModel)

        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.errorMessage)
        val tag = tags.linkedTags.single()
        assertEquals(writer.writtenIds.single(), tag.tagId)
        assertEquals(PET_ID, tag.petId)
        assertTrue(tag.showPhone)
        assertFalse(tag.showEmail)
        assertEquals(owner.phone, tag.contactPhone)
        assertNull(tag.contactEmail)
        // Link and contacts in one write: a second write could hang offline after the first
        assertEquals(listOf(linkCall(tag.tagId, showEmail = false)), tags.writes)
      }

  @Test
  fun eachContactChoiceIsSavedWithTheLinkInOneWrite() =
      runTest(testDispatcher) {
        listOf(true to true, true to false, false to true).forEach { (showPhone, showEmail) ->
          tags = FakePetTagRepository(ownerId = ownerId, ownerProfile = owner)
          val viewModel = loadedViewModel()
          viewModel.onShowPhoneChanged(showPhone)
          viewModel.onShowEmailChanged(showEmail)

          linkWith(viewModel)

          val choice = "showPhone=$showPhone, showEmail=$showEmail"
          assertEquals(choice, LinkTagStep.Success, viewModel.uiState.value.step)
          val tag = tags.linkedTags.single()
          assertEquals(choice, listOf(linkCall(tag.tagId, showPhone, showEmail)), tags.writes)
          assertEquals(choice, owner.phone.takeIf { showPhone }, tag.contactPhone)
          assertEquals(choice, owner.email.takeIf { showEmail }, tag.contactEmail)
        }
      }

  @Test
  fun theAddressIsNeverSavedOnTheTag() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()

        linkWith(viewModel)

        val tag = tags.linkedTags.single()
        assertEquals(owner.phone, tag.contactPhone)
        assertEquals(owner.email, tag.contactEmail)
        assertFalse(owner.homeArea in listOf(tag.contactPhone, tag.contactEmail))
      }

  @Test
  fun eachWriteFailureEndsInErrorWithItsMessageAndLinksNothing() =
      runTest(testDispatcher) {
        val messages =
            mapOf(
                TagWriteError.TAG_LOST to R.string.link_tag_lost_error,
                TagWriteError.READ_ONLY to R.string.link_tag_read_only_error,
                TagWriteError.NOT_ENOUGH_SPACE to R.string.link_tag_not_enough_space_error,
                TagWriteError.UNSUPPORTED to R.string.link_tag_unsupported_error,
                TagWriteError.NFC_UNAVAILABLE to R.string.link_tag_nfc_unavailable_error,
            )
        assertEquals(TagWriteError.entries.toSet(), messages.keys)
        val viewModel = loadedViewModel()

        messages.forEach { (error, message) ->
          writer.error = error
          linkWith(viewModel)

          viewModel.assertErrorWith(message)
          assertTrue(tags.linkedTags.isEmpty())
        }
      }

  @Test
  fun tagLinkedToAnotherPetEndsInErrorAndIsLeftAsIs() =
      runTest(testDispatcher) {
        val existing =
            PetTag(
                tagId = "0000000000000000000000000000ABCD",
                petId = "other-pet",
                ownerId = ownerId,
                linkedAtMillis = 0L,
            )
        tags =
            FakePetTagRepository(
                ownerId = ownerId,
                initialTags = listOf(existing),
                ownerProfile = owner,
            )
        writer.existingTagId = existing.tagId
        val viewModel = loadedViewModel()

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_already_linked_error)
        assertEquals(listOf(existing), tags.linkedTags)
        assertTrue(tags.writes.isEmpty())
      }

  @Test
  fun linkRefusedByTheServerLinksNothingAndIsNotRolledBack() =
      runTest(testDispatcher) {
        // Another owner linked the tag between the tap and the transaction.
        tags.failure = TagAlreadyLinkedException("taken")
        val viewModel = loadedViewModel()

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_already_linked_error)
        assertTrue(tags.linkedTags.isEmpty())
        assertEquals(listOf(linkCall(writer.writtenIds.single())), tags.writes)
      }

  @Test
  fun linkFailureEndsInErrorAndLinksNothing() =
      runTest(testDispatcher) {
        tags.failure = IllegalStateException("offline")
        val viewModel = loadedViewModel()

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_save_error)
        assertTrue(tags.linkedTags.isEmpty())
        // No undo attempted: the failed write changed nothing
        assertEquals(listOf(linkCall(writer.writtenIds.single())), tags.writes)
      }

  @Test
  fun retryAfterAFailedSaveLinksWithOneMoreWrite() =
      runTest(testDispatcher) {
        tags.failure = IllegalStateException("refused")
        val viewModel = loadedViewModel()
        viewModel.onShowPhoneChanged(false)
        linkWith(viewModel)

        tags.failure = null
        linkWith(viewModel)

        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
        val (first, second) = writer.writtenIds
        assertEquals(
            listOf(linkCall(first, showPhone = false), linkCall(second, showPhone = false)),
            tags.writes,
        )
        assertEquals(second, tags.linkedTags.single().tagId)
      }

  @Test
  fun missingOwnerProfileEndsInErrorBeforeTheTagIsWritten() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_save_error)
        assertTrue(writer.writtenIds.isEmpty())
        assertTrue(tags.writes.isEmpty())
      }

  @Test
  fun retryAfterAnErrorLinksTheTag() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()
        writer.error = TagWriteError.TAG_LOST
        linkWith(viewModel)

        writer.error = null
        linkWith(viewModel)

        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
        assertNull(viewModel.uiState.value.errorMessage)
        assertEquals(PET_ID, tags.linkedTags.single().petId)
      }

  @Test
  fun waitsForTheTagThenSavesItsLink() =
      runTest(testDispatcher) {
        val tap = TapOnDemandWriter()
        val viewModel = loadedViewModel()

        linkWith(viewModel, tap)
        assertEquals(LinkTagStep.WaitingForTag, viewModel.uiState.value.step)
        assertFalse(viewModel.uiState.value.canStart)

        tap.outcome.complete(Result.success(TagWriteOutcome.Written(tap.newTagId!!)))
        advanceUntilIdle()

        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
        assertEquals(tap.newTagId, tags.linkedTags.single().tagId)
      }

  @Test
  fun cancelWhileWaitingGoesBackToIdleAndLinksNothing() =
      runTest(testDispatcher) {
        val tap = TapOnDemandWriter()
        val viewModel = loadedViewModel()
        linkWith(viewModel, tap)

        viewModel.cancel()
        advanceUntilIdle()

        assertEquals(LinkTagStep.Idle, viewModel.uiState.value.step)
        assertTrue(viewModel.uiState.value.canStart)
        // A tap after the cancel is ignored.
        tap.outcome.complete(Result.success(TagWriteOutcome.Written(tap.newTagId!!)))
        advanceUntilIdle()
        assertEquals(LinkTagStep.Idle, viewModel.uiState.value.step)
        assertTrue(tags.linkedTags.isEmpty())
      }

  @Test
  fun cancelDoesNothingOnceLinked() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()
        linkWith(viewModel)

        viewModel.cancel()

        assertEquals(LinkTagStep.Success, viewModel.uiState.value.step)
      }

  @Test
  fun cannotStartOrChangeContactsWhileWaiting() =
      runTest(testDispatcher) {
        val tap = TapOnDemandWriter()
        val viewModel = loadedViewModel()
        linkWith(viewModel, tap)

        viewModel.onShowPhoneChanged(false)
        linkWith(viewModel)

        assertTrue(viewModel.uiState.value.showPhone)
        assertTrue(writer.writtenIds.isEmpty())
        assertEquals(LinkTagStep.WaitingForTag, viewModel.uiState.value.step)
      }

  @Test
  fun cannotStartWithNoContactShown() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()
        viewModel.onShowPhoneChanged(false)
        viewModel.onShowEmailChanged(false)

        linkWith(viewModel)

        assertEquals(LinkTagStep.Idle, viewModel.uiState.value.step)
        assertTrue(writer.writtenIds.isEmpty())
      }

  @Test
  fun ownerWithAPhone_loadsItAndThePhoneSwitchCanBeTurnedOff() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()

        assertEquals(owner.phone, viewModel.uiState.value.ownerPhone)
        assertTrue(viewModel.uiState.value.isPhoneShown)
        viewModel.onShowPhoneChanged(false)
        assertFalse(viewModel.uiState.value.isPhoneShown)
      }

  @Test
  fun ownerWithNoPhone_thePhoneIsOffCannotBeTurnedOnAndTheTagHasNone() =
      runTest(testDispatcher) {
        users.saveUser(owner.copy(phone = ""))
        val viewModel = loadedViewModel()

        viewModel.onShowPhoneChanged(true)

        val state = viewModel.uiState.value
        assertEquals("", state.ownerPhone)
        assertFalse(state.hasPhone)
        assertFalse(state.isPhoneShown)
        assertTrue(state.canStart) // The email is enough
        linkWith(viewModel)
        val tag = tags.linkedTags.single()
        assertFalse(tag.showPhone)
        assertNull(tag.contactPhone)
        assertEquals(owner.email, tag.contactEmail)
      }

  @Test
  fun ownerWithNoPhone_cannotStartWithTheEmailHidden() =
      runTest(testDispatcher) {
        users.saveUser(owner.copy(phone = "  "))
        val viewModel = loadedViewModel()

        viewModel.onShowEmailChanged(false)

        assertFalse(viewModel.uiState.value.canStart)
        linkWith(viewModel)
        assertTrue(writer.writtenIds.isEmpty())
      }

  @Test
  fun profileThatCannotBeLoaded_saysSoAndTheEmailCanStillBeUsed() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()

        val state = viewModel.uiState.value
        assertTrue(state.phoneLoadFailed)
        assertNull(state.ownerPhone)
        assertFalse(state.hasPhone)
        assertTrue(state.canStart) // The email is enough
      }

  @Test
  fun retryAfterAFailedProfileLoad_readsThePhoneAndTheSwitchCanBeTurnedOn() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()
        users.saveUser(owner)

        viewModel.retryOwnerPhone()
        advanceUntilIdle()
        viewModel.onShowPhoneChanged(false)
        viewModel.onShowPhoneChanged(true)

        val state = viewModel.uiState.value
        assertFalse(state.phoneLoadFailed)
        assertEquals(owner.phone, state.ownerPhone)
        assertTrue(state.isPhoneShown)
      }

  @Test
  fun retryThatFailsAgain_stillSaysTheProfileCouldNotBeLoaded() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()
        val readsBefore = users.getUserCalls

        viewModel.retryOwnerPhone()
        advanceUntilIdle()

        assertEquals(readsBefore + 1, users.getUserCalls) // The profile was really read again
        assertTrue(viewModel.uiState.value.phoneLoadFailed)
        assertNull(viewModel.uiState.value.ownerPhone)
      }

  @Test
  fun retryTappedTwiceWhileLoading_readsTheProfileOnlyOnce() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()
        val readsBefore = users.getUserCalls
        users.gate = CompletableDeferred()

        viewModel.retryOwnerPhone()
        advanceUntilIdle() // The first read is still running
        viewModel.retryOwnerPhone()
        users.saveUser(owner)
        users.gate!!.complete(Unit)
        advanceUntilIdle()

        // A second read could fail late and overwrite this success with phoneLoadFailed
        assertEquals(readsBefore + 1, users.getUserCalls)
        val state = viewModel.uiState.value
        assertFalse(state.phoneLoadFailed)
        assertEquals(owner.phone, state.ownerPhone)
      }

  @Test
  fun retryWhileLinking_isIgnored() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()
        users.gate = CompletableDeferred()
        linkWith(viewModel) // Holds on the profile read, before the tap
        val readsBefore = users.getUserCalls

        viewModel.retryOwnerPhone()
        advanceUntilIdle()

        assertEquals(LinkTagStep.WaitingForTag, viewModel.uiState.value.step)
        assertEquals(readsBefore, users.getUserCalls)
        users.gate!!.complete(Unit)
      }

  @Test
  fun retryAfterTheProfileLoaded_isIgnored() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()
        val readsBefore = users.getUserCalls

        viewModel.retryOwnerPhone()
        advanceUntilIdle()

        assertEquals(readsBefore, users.getUserCalls)
      }

  @Test
  fun linkAfterAFailedProfileLoad_showsThePhoneButLeavesItOffLikeTheTag() =
      runTest(testDispatcher) {
        users.deleteUser(ownerId)
        val viewModel = loadedViewModel()
        users.saveUser(owner)

        linkWith(viewModel)

        val state = viewModel.uiState.value
        assertEquals(LinkTagStep.Success, state.step)
        assertFalse(state.phoneLoadFailed)
        assertEquals(owner.phone, state.ownerPhone)
        // The phone was off when linking started: the row says so, like the tag
        assertFalse(state.isPhoneShown)
        assertFalse(tags.linkedTags.single().showPhone)
      }

  @Test
  fun phoneRemovedAfterTheScreenOpened_isNotShownOnTheTag() =
      runTest(testDispatcher) {
        val viewModel = loadedViewModel()
        users.saveUser(owner.copy(phone = ""))

        linkWith(viewModel)

        val tag = tags.linkedTags.single()
        assertFalse(tag.showPhone)
        assertNull(tag.contactPhone)
        assertTrue(tag.showEmail)
      }

  @Test
  fun cancellationReturnedByARepositoryEndsInErrorInsteadOfStayingInWriting() =
      runTest(testDispatcher) {
        val cancelling =
            object : PetTagRepository by tags {
              override suspend fun linkTag(
                  tagId: String,
                  petId: String,
                  showPhone: Boolean,
                  showEmail: Boolean,
              ): Result<Unit> = Result.failure(CancellationException("task cancelled"))
            }
        val viewModel = loadedViewModel(tagRepository = cancelling)

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_save_error)
        assertTrue(tags.linkedTags.isEmpty())
      }

  @Test
  fun cancellationThrownByARepositoryEndsInErrorInsteadOfStayingInWriting() =
      runTest(testDispatcher) {
        // Like PetTagRepositoryFirestore when Tasks.await throws for a task Firebase cancelled.
        val cancelling =
            object : PetTagRepository by tags {
              override suspend fun linkTag(
                  tagId: String,
                  petId: String,
                  showPhone: Boolean,
                  showEmail: Boolean,
              ): Result<Unit> = throw CancellationException("task cancelled")
            }
        val viewModel = loadedViewModel(tagRepository = cancelling)

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_save_error)
        assertTrue(tags.linkedTags.isEmpty())
      }

  @Test
  fun closingTheScreenAfterTheTapStillLinksWithTheChosenContacts() =
      runTest(testDispatcher) {
        val saveGate = CompletableDeferred<Unit>()
        val slowLink =
            object : PetTagRepository by tags {
              override suspend fun linkTag(
                  tagId: String,
                  petId: String,
                  showPhone: Boolean,
                  showEmail: Boolean,
              ): Result<Unit> {
                saveGate.await()
                return tags.linkTag(tagId, petId, showPhone, showEmail)
              }
            }
        val viewModel = loadedViewModel(tagRepository = slowLink)
        viewModel.onShowEmailChanged(false)
        linkWith(viewModel)
        assertEquals(LinkTagStep.Writing, viewModel.uiState.value.step)

        viewModel.viewModelScope.cancel() // The screen closes while the link is saved.
        saveGate.complete(Unit)
        advanceUntilIdle()

        val tag = tags.linkedTags.single()
        assertFalse(tag.showEmail)
        assertNull(tag.contactEmail)
        assertEquals(listOf(linkCall(tag.tagId, showEmail = false)), tags.writes)
      }

  @Test
  fun linkThatThrowsEndsInErrorInsteadOfStayingInWriting() =
      runTest(testDispatcher) {
        // Repositories should return failures, but a throw must not leave the screen stuck.
        val throwing =
            object : PetTagRepository by tags {
              override suspend fun linkTag(
                  tagId: String,
                  petId: String,
                  showPhone: Boolean,
                  showEmail: Boolean,
              ): Result<Unit> = throw IllegalStateException("offline")
            }
        val viewModel = loadedViewModel(tagRepository = throwing)

        linkWith(viewModel)

        viewModel.assertErrorWith(R.string.link_tag_save_error)
        assertTrue(tags.linkedTags.isEmpty())
      }

  @Test
  fun closingTheScreenWhileWaitingLinksNothing() =
      runTest(testDispatcher) {
        val tap = TapOnDemandWriter()
        val viewModel = loadedViewModel()
        linkWith(viewModel, tap)

        viewModel.viewModelScope.cancel()
        tap.outcome.complete(Result.success(TagWriteOutcome.Written(tap.newTagId!!)))
        advanceUntilIdle()

        assertTrue(tags.linkedTags.isEmpty())
      }

  /** Counts the [getUser] calls, and holds each one until [gate] completes while it is set. */
  private class CountingUserRepository(private val delegate: UserRepository) :
      UserRepository by delegate {
    var getUserCalls = 0
      private set

    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getUser(uid: String): Result<UserProfile> {
      getUserCalls++
      gate?.await()
      return delegate.getUser(uid)
    }
  }

  /** Waits until the test completes [outcome], like a user who taps the tag later. */
  private class TapOnDemandWriter : TagWriter {
    val outcome = CompletableDeferred<Result<TagWriteOutcome>>()
    var newTagId: String? = null

    override suspend fun writeOnNextTap(newTagId: String): Result<TagWriteOutcome> {
      this.newTagId = newTagId
      return outcome.await()
    }
  }

  private companion object {
    const val PET_ID = "pet-1"
  }
}
