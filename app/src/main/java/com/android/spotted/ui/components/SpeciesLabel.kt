// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.ui.components

import androidx.annotation.StringRes
import com.android.spotted.R
import com.android.spotted.model.Pet.Species

/** Name of the species, the same on every screen. */
@StringRes
internal fun Species.labelRes(): Int =
    when (this) {
      Species.DOG -> R.string.add_pets_species_dog
      Species.CAT -> R.string.add_pets_species_cat
      Species.OTHER -> R.string.add_pets_species_other
    }
