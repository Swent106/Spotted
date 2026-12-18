// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.linktag

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.R
import com.android.spotted.data.Pet.PetRepositoryFirestore
import com.android.spotted.data.network.NetworkMonitorAndroid
import com.android.spotted.data.photo.PhotoRepositoryFirestore
import com.android.spotted.data.tag.PetTagRepositoryFirestore
import com.android.spotted.data.user.UserRepositoryFirestore
import com.android.spotted.model.Pet.PetRepository
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.network.NetworkMonitor
import com.android.spotted.model.network.observeOnline
import com.android.spotted.model.tag.PetTagRepository
import com.android.spotted.model.tag.TagAlreadyLinkedException
import com.android.spotted.model.tag.TagLinker
import com.android.spotted.model.tag.TagWriteError
import com.android.spotted.model.tag.TagWriteException
import com.android.spotted.model.tag.TagWriter
import com.android.spotted.model.user.UserProfile
import com.android.spotted.model.user.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Links an NFC tag to pet [petId]: waits for a tap, writes the pet's Spotted URL on the tag, then
 * links it together with which of the owner's contacts finders can see (phone and email only, never
 * the address), in one write.
 *
 * The [TagWriter] is passed to [start] rather than to the constructor: it is tied to the screen's
 * Activity, which a rotation replaces while this ViewModel lives on. Taking it per call means a
 * retry always uses the current screen's writer and this ViewModel never keeps an old Activity.
 */
class LinkTagViewModel(
    private val petId: String,
    private val petTagRepository: PetTagRepository,
    private val petRepository: PetRepository,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    /** Offline, linking can't start and says why; without one, the phone is taken as online. */
    private val networkMonitor: NetworkMonitor? = null,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(LinkTagUiState(isOffline = networkMonitor?.isOnline() == false))
  val uiState: StateFlow<LinkTagUiState> = _uiState.asStateFlow()

  private val linker = TagLinker(petTagRepository)
  private var linkJob: Job? = null
  private var phoneJob: Job? = null

  init {
    loadPet()
    loadOwnerPhone()
    networkMonitor.observeOnline(viewModelScope) { online ->
      _uiState.update { it.copy(isOffline = !online) }
    }
  }

  /** Ignored while the owner has no phone number: there is nothing to show. */
  fun onShowPhoneChanged(show: Boolean) {
    if (isEditable() && _uiState.value.hasPhone) _uiState.update { it.copy(showPhone = show) }
  }

  fun onShowEmailChanged(show: Boolean) {
    if (isEditable()) _uiState.update { it.copy(showEmail = show) }
  }

  /**
   * Reads the owner's profile again after [LinkTagUiState.phoneLoadFailed]; ignored otherwise, and
   * while a read is still running, so a late failure can't overwrite a newer success.
   */
  fun retryOwnerPhone() {
    if (phoneJob?.isActive == true) return
    if (isEditable() && _uiState.value.phoneLoadFailed) loadOwnerPhone()
  }

  /**
   * Starts linking when [LinkTagUiState.canStart]: waits for a tag tapped on [tagWriter], then
   * links it. Ends in [LinkTagStep.Success], or in [LinkTagStep.Error] with nothing linked.
   */
  fun start(tagWriter: TagWriter) {
    val state = _uiState.value
    if (!state.canStart) return
    _uiState.update { it.copy(step = LinkTagStep.WaitingForTag, errorMessage = null) }
    linkJob = viewModelScope.launch {
      val result =
          try {
            link(tagWriter, showPhone = state.isPhoneShown, showEmail = state.showEmail)
          } catch (exception: Exception) {
            // Repositories should return failures, but one that throws must still end in Error,
            // not leave the screen on Writing. CancellationException is handled just below.
            Result.failure(exception)
          }
      // Rethrows only if this job was really cancelled (cancel(), or the ViewModel cleared). A
      // CancellationException from a repository (e.g. a Firebase task cancelled on its side) is a
      // failure like any other: rethrowing it would leave the step stuck.
      if (result.exceptionOrNull() is CancellationException) ensureActive()
      _uiState.update {
        result.fold(
            onSuccess = { _ -> it.copy(step = LinkTagStep.Success, errorMessage = null) },
            onFailure = { error ->
              it.copy(step = LinkTagStep.Error, errorMessage = messageFor(error))
            },
        )
      }
    }
  }

  /**
   * Stops waiting for a tag, e.g. when the screen pauses, and goes back to [LinkTagStep.Idle]. Once
   * a tag was tapped, saving the link is not interrupted.
   */
  fun cancel() {
    if (_uiState.value.step != LinkTagStep.WaitingForTag) return
    linkJob?.cancel()
    linkJob = null
    _uiState.update { it.copy(step = LinkTagStep.Idle) }
  }

  private suspend fun link(
      tagWriter: TagWriter,
      showPhone: Boolean,
      showEmail: Boolean,
  ): Result<Unit> {
    // Loaded before the tap, so a missing profile fails with nothing written on the tag. The
    // repository reads the phone and email itself when it links.
    val owner =
        loadOwner().getOrElse {
          return Result.failure(it)
        }
    // The profile was read: the phone row shows the number, even if it failed to load when the
    // screen opened. showPhone becomes what this link uses, so the row matches the tag.
    _uiState.update {
      it.copy(ownerPhone = owner.phone.trim(), phoneLoadFailed = false, showPhone = showPhone)
    }
    // The owner's current number: if it was removed since the screen opened, the tag doesn't show
    // an empty one (a "Call" that dials nothing).

    val write = tagWriter.writeOnNextTap(linker.newTagId())
    // Once a tag is tapped, finish even if the screen closes: the tag already holds the pet's URL,
    // and the owner should find it linked when they come back.
    return withContext(NonCancellable) {
      _uiState.update { it.copy(step = LinkTagStep.Writing) }
      linker.link(
          write,
          petId,
          showPhone = showPhone && owner.phone.isNotBlank(),
          showEmail = showEmail,
      )
    }
  }

  private suspend fun loadOwner(): Result<UserProfile> {
    val uid =
        authRepository.currentUser.value?.uid
            ?: return Result.failure(IllegalStateException("No signed-in user"))
    return userRepository.getUser(uid)
  }

  private fun loadPet() {
    viewModelScope.launch {
      petRepository
          .getPet(petId)
          .fold(
              onSuccess = { pet -> _uiState.update { it.copy(petName = pet.name) } },
              onFailure = {
                _uiState.update {
                  it.copy(step = LinkTagStep.Error, errorMessage = R.string.link_tag_load_error)
                }
              },
          )
    }
  }

  /**
   * Reads the owner's phone number, so the phone switch is off and disabled when there is none. If
   * the profile can't be read, the switch stays disabled and [LinkTagUiState.phoneLoadFailed] says
   * so: the email can still be shown, and [retryOwnerPhone] or [link] read the profile again.
   */
  private fun loadOwnerPhone() {
    phoneJob = viewModelScope.launch {
      loadOwner()
          .fold(
              onSuccess = { owner ->
                _uiState.update {
                  it.copy(ownerPhone = owner.phone.trim(), phoneLoadFailed = false)
                }
              },
              onFailure = { _uiState.update { it.copy(phoneLoadFailed = true) } },
          )
    }
  }

  private fun isEditable(): Boolean =
      _uiState.value.step == LinkTagStep.Idle || _uiState.value.step == LinkTagStep.Error

  @StringRes
  private fun messageFor(error: Throwable): Int =
      when (error) {
        is TagAlreadyLinkedException -> R.string.link_tag_already_linked_error
        is TagWriteException ->
            when (error.error) {
              TagWriteError.TAG_LOST -> R.string.link_tag_lost_error
              TagWriteError.READ_ONLY -> R.string.link_tag_read_only_error
              TagWriteError.NOT_ENOUGH_SPACE -> R.string.link_tag_not_enough_space_error
              TagWriteError.UNSUPPORTED -> R.string.link_tag_unsupported_error
              TagWriteError.NFC_UNAVAILABLE -> R.string.link_tag_nfc_unavailable_error
            }
        // Lost the connection between Start and the tap: say so, not a generic error
        else ->
            if (networkMonitor?.isOnline() == false) R.string.link_tag_offline_error
            else R.string.link_tag_save_error
      }

  companion object {
    fun factory(petId: String): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
        LinkTagViewModel(
            petId = petId,
            petTagRepository = PetTagRepositoryFirestore(),
            petRepository =
                PetRepositoryFirestore(photoRepository = PhotoRepositoryFirestore(application)),
            userRepository = UserRepositoryFirestore(),
            authRepository = AuthRepositoryProvider.authRepository,
            networkMonitor = NetworkMonitorAndroid(application),
        )
      }
    }
  }
}
