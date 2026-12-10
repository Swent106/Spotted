// Portions of this code were generated with the help of Copilot.
// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.tag

class TagAlreadyLinkedException(tagId: String) :
    IllegalStateException("Tag $tagId is already linked to another owner")

interface PetTagRepository {
  /**
   * A new random tag id, to write on a blank tag before linking it: 32 uppercase hexadecimal
   * characters, the format the `petTags` security rules accept.
   */
  fun getNewId(): String

  /**
   * Links tag [tagId] to [petId] with the signed-in owner's phone and email, in one write: either
   * the link and the chosen contacts are both saved, or nothing is. A hidden contact is saved as
   * `null`. Fails if both contacts are hidden, or if the tag belongs to another owner
   * ([TagAlreadyLinkedException]).
   */
  suspend fun linkTag(
      tagId: String,
      petId: String,
      showPhone: Boolean,
      showEmail: Boolean,
  ): Result<Unit>

  /** No caller since #630 linked the contacts with the tag; kept for a later unlink screen. */
  suspend fun unlinkTag(tagId: String): Result<Unit>

  suspend fun getTag(tagId: String): Result<PetTag?>

  suspend fun getTagForPet(petId: String): Result<PetTag?>

  /**
   * Changes which contacts finders see on a linked tag. No caller since #630 saved them with
   * [linkTag]; kept for a later screen that edits them.
   */
  suspend fun setVisibleContacts(
      tagId: String,
      showPhone: Boolean,
      showEmail: Boolean,
      phone: String?,
      email: String?,
  ): Result<Unit>
}
