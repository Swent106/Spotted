// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import com.android.spotted.R
import com.android.spotted.model.Pet.Species
import org.junit.Assert.assertEquals
import org.junit.Test

class AvatarKindTest {

  @Test
  fun eachSpecies_getsItsIllustration() {
    assertEquals(AvatarKind.CAT, Species.CAT.avatarKind())
    assertEquals(AvatarKind.DOG, Species.DOG.avatarKind())
    assertEquals(AvatarKind.OTHER_PET, Species.OTHER.avatarKind())
    // An unknown species gets the paw too
    assertEquals(AvatarKind.OTHER_PET, (null as Species?).avatarKind())
  }

  @Test
  fun eachKind_drawsItsOwnIllustration() {
    assertEquals(R.drawable.avatar_person, AvatarKind.USER.drawable)
    assertEquals(R.drawable.avatar_cat, AvatarKind.CAT.drawable)
    assertEquals(R.drawable.avatar_dog, AvatarKind.DOG.drawable)
    assertEquals(R.drawable.avatar_paw, AvatarKind.OTHER_PET.drawable)
  }
}
