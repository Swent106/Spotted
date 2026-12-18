// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui

import com.android.spotted.model.Location
import com.android.spotted.model.Pet.Species
import com.android.spotted.model.alert.Alert
import com.android.spotted.model.auth.FakeAuthRepository
import com.android.spotted.model.distanceKm
import com.android.spotted.model.fakes.FakeAlertRepository
import com.android.spotted.model.fakes.ScriptedPreferencesRepository
import com.android.spotted.model.notification.FakeNotificationPreferencesRepository
import com.android.spotted.model.notification.NotificationPreferences
import com.android.spotted.model.notification.NotificationPreferencesRepository
import com.android.spotted.model.notification.Notifier
import com.android.spotted.model.notification.QuietHours
import com.android.spotted.model.notification.SightingNotification
import com.android.spotted.model.thanks.Thanks
import com.android.spotted.model.user.FakeUserRepository
import com.android.spotted.model.user.UserProfile
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NearbyAlertsViewModelTest {

  private val authRepository = FakeAuthRepository()
  private val userRepository = FakeUserRepository()
  private val alertRepository = FakeAlertRepository()
  private val notifier = RecordingNotifier()
  private val preferences = FakeNotificationPreferencesRepository()
  private var nowMillis = millisAt(hour = 12, minute = 0)
  private lateinit var uid: String

  @Before
  fun setUp() = runTest {
    Dispatchers.setMain(UnconfinedTestDispatcher())
    uid = authRepository.signInWithGoogle("token").getOrThrow().uid
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun newAlertNearHome_isNotified_withItsDistance() = runTest {
    saveProfile(home = HOME)
    startWatching()

    publish(alert("a1", NEAR))

    assertEquals(listOf("a1"), notifier.alertIds)
    assertEquals(HOME.distanceKm(NEAR), notifier.distances.single(), 1e-9)
  }

  @Test
  fun alertsOpenAtStart_areNotNotified() = runTest {
    saveProfile(home = HOME)
    publish(alert("a1", NEAR))

    startWatching()
    publish(alert("a2", NEAR))

    assertEquals(listOf("a2"), notifier.alertIds)
  }

  @Test
  fun ownAlert_andFarAlert_areNotNotified() = runTest {
    saveProfile(home = HOME)
    startWatching()

    publish(alert("mine", NEAR, ownerId = uid))
    publish(alert("far", FAR))

    assertEquals(emptyList<String>(), notifier.alertIds)
  }

  @Test
  fun withoutHomePin_nothingIsNotified() = runTest {
    saveProfile(home = null)
    startWatching()

    publish(alert("a1", NEAR))

    assertEquals(emptyList<String>(), notifier.alertIds)
  }

  @Test
  fun signedOut_nothingIsNotified() = runTest {
    saveProfile(home = HOME)
    authRepository.signOut()
    startWatching()

    publish(alert("a1", NEAR))

    assertEquals(emptyList<String>(), notifier.alertIds)
  }

  @Test
  fun radiusChange_restartsWatching_withTheNewRadius() = runTest {
    saveProfile(home = HOME, radiusKm = 1)
    startWatching()
    publish(alert("far", FAR))

    saveProfile(home = HOME, radiusKm = 5)
    publish(alert("far2", FAR))

    // "far" was already open when the new radius started: only "far2" is news
    assertEquals(listOf("far2"), notifier.alertIds)
  }

  @Test
  fun withNearbyAlertsTurnedOff_nothingIsNotified_andTurningThemBackOnDoesNotReplayThem() =
      runTest {
        saveProfile(home = HOME)
        preferences.savePreferences(uid, NotificationPreferences(lostPetNearHome = false))
        startWatching()

        publish(alert("a1", NEAR))
        assertEquals("nearby alerts are turned off", emptyList<String>(), notifier.alertIds)

        preferences.savePreferences(uid, NotificationPreferences())
        publish(alert("a2", NEAR))
        assertEquals(listOf("a2"), notifier.alertIds)
      }

  @Test
  fun turningOtherTypesOff_stillNotifiesNearbyAlerts() = runTest {
    saveProfile(home = HOME)
    preferences.savePreferences(
        uid,
        NotificationPreferences(newSightingOnMyAlert = false, thanksReceived = false),
    )
    startWatching()

    publish(alert("a1", NEAR))

    assertEquals(listOf("a1"), notifier.alertIds)
    assertEquals(emptyList<String>(), notifier.silentIds)
  }

  @Test
  fun duringQuietHours_alertsArePostedSilently_andNormallyOnceTheyEnd() = runTest {
    saveProfile(home = HOME)
    preferences.savePreferences(
        uid,
        NotificationPreferences(quietHours = QuietHours(startMinute = 22 * 60, endMinute = 7 * 60)),
    )
    startWatching()

    nowMillis = millisAt(hour = 2, minute = 0)
    publish(alert("night", NEAR))
    nowMillis = millisAt(hour = 7, minute = 0)
    publish(alert("morning", NEAR))

    assertEquals(listOf("night", "morning"), notifier.alertIds)
    assertEquals(listOf("night"), notifier.silentIds)
  }

  @Test
  fun unreadablePreferences_notifyNormally() = runTest {
    saveProfile(home = HOME)
    preferences.failure = RuntimeException("offline")
    startWatching()

    publish(alert("a1", NEAR))

    assertEquals(listOf("a1"), notifier.alertIds)
    assertEquals(emptyList<String>(), notifier.silentIds)
  }

  @Test
  fun nearbyAlertsTurnedOff_thenAFailedRead_stillNotifiesNothing() = runTest {
    saveProfile(home = HOME)
    val scripted = ScriptedPreferencesRepository()
    NearbyAlertsViewModel(
        authRepository,
        userRepository,
        alertRepository,
        notifier,
        scripted,
        { nowMillis },
        ZoneOffset.UTC,
    )

    scripted.send(Result.success(NotificationPreferences(lostPetNearHome = false)))
    scripted.send(Result.failure(RuntimeException("offline")))
    publish(alert("a1", NEAR))

    assertEquals("the failed read keeps them off", emptyList<String>(), notifier.alertIds)
  }

  @Test
  fun preferencesThatThrowWhenRead_stillLetAlertsBeNotified() = runTest {
    saveProfile(home = HOME)
    NearbyAlertsViewModel(
        authRepository,
        userRepository,
        alertRepository,
        notifier,
        ThrowingPreferencesRepository(),
        { nowMillis },
        ZoneOffset.UTC,
    )

    publish(alert("a1", NEAR))

    assertEquals(listOf("a1"), notifier.alertIds)
  }

  private fun startWatching() =
      NearbyAlertsViewModel(
          authRepository,
          userRepository,
          alertRepository,
          notifier,
          preferences,
          { nowMillis },
          ZoneOffset.UTC,
      )

  private suspend fun saveProfile(home: Location?, radiusKm: Int = 3) {
    userRepository.saveUser(
        UserProfile(
            uid = uid,
            name = "Me",
            email = "me@spotted.test",
            homeLocation = home,
            alertRadiusKm = radiusKm,
        )
    )
  }

  private suspend fun publish(alert: Alert) {
    alertRepository.publishAlert(alert).getOrThrow()
  }

  private fun alert(id: String, location: Location, ownerId: String = "someone") =
      Alert(
          id = id,
          petId = "pet-$id",
          ownerId = ownerId,
          lastKnownLocation = location,
          lostAtMillis = 0L,
          petName = "Milo",
          petSpecies = Species.DOG,
      )

  /** Preferences whose reading throws instead of returning a failure. */
  private class ThrowingPreferencesRepository : NotificationPreferencesRepository {
    override suspend fun getPreferences(uid: String) = error("broken")

    override fun observePreferences(uid: String): Flow<Result<NotificationPreferences>> = flow {
      error("broken")
    }

    override suspend fun savePreferences(
        uid: String,
        preferences: NotificationPreferences,
        before: NotificationPreferences?,
    ): Result<Unit> = error("broken")
  }

  private class RecordingNotifier : Notifier {
    val alertIds = mutableListOf<String>()
    val distances = mutableListOf<Double>()
    val silentIds = mutableListOf<String>()

    override fun notifySighting(notification: SightingNotification, silent: Boolean) = Unit

    override fun notifyThanks(thanks: Thanks, silent: Boolean) = Unit

    override fun notifyNearbyAlert(alert: Alert, distanceKm: Double, silent: Boolean) {
      alertIds += alert.id
      distances += distanceKm
      if (silent) silentIds += alert.id
    }
  }

  private companion object {
    /** A time on 30 Nov 2026 in UTC, the zone the ViewModel is given. */
    fun millisAt(hour: Int, minute: Int) =
        LocalDateTime.of(2026, 11, 30, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    val HOME = Location(46.5197, 6.6323)
    // About 560 m and 3.3 km north of HOME
    val NEAR = Location(46.5247, 6.6323)
    val FAR = Location(46.5497, 6.6323)
  }
}
