// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.android.spotted.data.alert.AlertRepositoryFirestore
import com.android.spotted.data.notification.NotificationPreferencesRepositoryFirestore
import com.android.spotted.data.notification.NotificationRepositoryDefault
import com.android.spotted.data.sighting.SightingRepositoryFirestore
import com.android.spotted.data.thanks.ThanksRepositoryFirestore
import com.android.spotted.model.auth.AuthRepository
import com.android.spotted.model.auth.AuthRepositoryProvider
import com.android.spotted.model.notification.NotificationDelivery
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.NotificationRepository
import com.android.spotted.model.notification.NotificationType
import com.android.spotted.model.notification.Notifier
import com.android.spotted.model.notification.SightingNotification
import com.android.spotted.model.notification.minuteOfDay
import com.android.spotted.model.notification.newIds
import com.android.spotted.model.notification.shouldNotify
import com.android.spotted.model.thanks.Thanks
import com.android.spotted.model.thanks.ThanksRepository
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Posts a system notification for each sighting reported on the signed-in owner's alerts, and for
 * each thanks the signed-in helper receives ([thanksRepository], #667), while the app is running.
 * It belongs to the activity rather than a screen: it keeps watching with the app in the
 * background, and survives a rotation, which would otherwise notify everything again.
 *
 * Sightings already pending, and thanks already received, when the watch starts are not notified,
 * only later ones; the Notifications screen and the Helper profile show the rest. A failed read
 * notifies nothing.
 *
 * The owner's [NotificationPreferences] decide how each one is posted: not at all if they turned
 * sightings (or thanks) off, silently during their quiet hours ([now] in [zone]). Until they are
 * read, or if they can't be, everything is on.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SightingNotifierViewModel(
    private val authRepository: AuthRepository,
    private val notificationRepository: NotificationRepository,
    private val notifier: Notifier,
    private val preferencesRepository: NotificationPreferencesRepository,
    private val now: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val thanksRepository: ThanksRepository? = null,
) : ViewModel() {

  private val _uiState = MutableStateFlow(SightingNotifierUiState())
  val uiState: StateFlow<SightingNotifierUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      authRepository.currentUser
          .map { it?.uid }
          .distinctUntilChanged()
          .onEach { uid -> _uiState.value = SightingNotifierUiState(isSignedIn = uid != null) }
          .flatMapLatest { uid -> if (uid == null) emptyFlow() else notifyNewsOf(uid) }
          .collect {}
    }
  }

  /**
   * Posts each new sighting of [ownerId], and each new thanks to them, as their preferences say.
   */
  private fun notifyNewsOf(ownerId: String): Flow<Unit> = flow {
    coroutineScope {
      // The latest preferences read; null until then, which means everything on
      var preferences: NotificationPreferences? = null
      launch {
        preferencesRepository
            .observePreferences(ownerId)
            // Reading them may throw: notifications then go on with the last ones known
            .catch {}
            .collect { result ->
              // A failed read keeps the last preferences known
              result.getOrNull()?.let { preferences = it }
            }
      }
      fun deliveryOf(type: NotificationType) =
          shouldNotify(type, preferences, minuteOfDay(now(), zone))
      thanksRepository?.let { thanks ->
        launch {
          newThanksTo(ownerId, thanks).collect {
            val delivery = deliveryOf(NotificationType.THANKS_RECEIVED)
            if (delivery != NotificationDelivery.NONE) {
              notifier.notifyThanks(it, silent = delivery == NotificationDelivery.SILENT)
            }
          }
        }
      }
      newSightingsOf(ownerId).collect { sighting ->
        val delivery = deliveryOf(NotificationType.NEW_SIGHTING_ON_MY_ALERT)
        if (delivery != NotificationDelivery.NONE) {
          notifier.notifySighting(sighting, silent = delivery == NotificationDelivery.SILENT)
        }
      }
    }
  }

  /** Each thanks to [helperId] that appears after the first list loaded, once. */
  private fun newThanksTo(helperId: String, repository: ThanksRepository): Flow<Thanks> = flow {
    // Null until the first list loaded: that list is the starting point, not news
    var alreadyNotified: Set<String>? = null
    repository
        .observeThanksReceived(helperId)
        // A read that throws notifies nothing more; sightings go on
        .catch {}
        .collect { result ->
          val current = result.getOrNull() ?: return@collect
          val currentIds = current.map { it.id }
          alreadyNotified?.let { notified ->
            val fresh = newIds(notified, currentIds).toSet()
            current.filter { it.id in fresh }.forEach { emit(it) }
          }
          alreadyNotified = alreadyNotified.orEmpty() + currentIds
        }
  }

  /** Each sighting of [ownerId] that appears after the first list loaded, once. */
  private fun newSightingsOf(ownerId: String): Flow<SightingNotification> = flow {
    // Null until the first list loaded: that list is the starting point, not news
    var alreadyNotified: Set<String>? = null
    notificationRepository.observePendingSightings(ownerId).collect { result ->
      val current = result.getOrNull() ?: return@collect
      val currentIds = current.map { it.sightingId }
      alreadyNotified?.let { notified ->
        val fresh = newIds(notified, currentIds).toSet()
        current.filter { it.sightingId in fresh }.forEach { emit(it) }
      }
      alreadyNotified = alreadyNotified.orEmpty() + currentIds
    }
  }

  companion object {
    /** Builds the ViewModel around a [Notifier], which needs the app's context to exist. */
    val Factory: (Notifier) -> ViewModelProvider.Factory = { notifier ->
      viewModelFactory {
        initializer {
          SightingNotifierViewModel(
              authRepository = AuthRepositoryProvider.authRepository,
              notificationRepository =
                  NotificationRepositoryDefault(
                      alertRepository = AlertRepositoryFirestore(),
                      sightingRepository = SightingRepositoryFirestore(),
                  ),
              notifier = notifier,
              preferencesRepository = NotificationPreferencesRepositoryFirestore(),
              thanksRepository = ThanksRepositoryFirestore(),
          )
        }
      }
    }
  }
}
