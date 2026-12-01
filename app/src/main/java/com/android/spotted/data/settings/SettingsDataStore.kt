// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The app's only DataStore on `settings.preferences_pb`. Always go through this property: two
 * DataStores on the same file make the app crash, and several ViewModels read the settings.
 */
val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
