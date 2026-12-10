// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.alert

import org.junit.Assert.assertEquals
import org.junit.Test

/** Alerts saved before several photos (#563) only have the one `petPhotoUrl`. */
class AlertDtoLegacyPhotoTest {

  @Test
  fun onlyTheOldPhoto_isReadAsTheList() {
    val alert = AlertDto(id = "a", petPhotoUrl = "old").toDomain()

    assertEquals(listOf("old"), alert?.petPhotoUrls)
  }

  @Test
  fun theListWins_overTheOldPhoto() {
    val alert = AlertDto(id = "a", petPhotoUrls = listOf("new"), petPhotoUrl = "old").toDomain()

    assertEquals(listOf("new"), alert?.petPhotoUrls)
  }

  @Test
  fun noPhotoAtAll_isAnEmptyList() {
    assertEquals(emptyList<String>(), AlertDto(id = "a").toDomain()?.petPhotoUrls)
  }
}
