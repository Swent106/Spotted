// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.model.tag

/**
 * The rules for linking a tag to a pet, once the tag has been written by a [TagWriter].
 *
 * Firestore, not the tag, decides whether a tag is taken: a tag whose Spotted URL points to an
 * existing `petTags` document is refused, while a tag whose URL points to nothing (an earlier link
 * that failed, or a tag that was unlinked) is reused with the id it already holds.
 */
class TagLinker(private val petTagRepository: PetTagRepository) {

  /** A new tag id, to pass to [TagWriter.writeOnNextTap]. */
  fun newTagId(): String = petTagRepository.getNewId()

  /**
   * Links the tag described by [write] to [petId], showing finders the contacts chosen by
   * [showPhone] and [showEmail], in one write. A failed [write] links nothing and its failure is
   * returned as is. A tag already linked, to any pet, fails with [TagAlreadyLinkedException].
   */
  suspend fun link(
      write: Result<TagWriteOutcome>,
      petId: String,
      showPhone: Boolean,
      showEmail: Boolean,
  ): Result<Unit> {
    val outcome = write.getOrElse {
      return Result.failure(it)
    }
    return when (outcome) {
      is TagWriteOutcome.Written ->
          petTagRepository.linkTag(outcome.tagId, petId, showPhone, showEmail)
      is TagWriteOutcome.AlreadySpotted -> linkIfFree(outcome.tagId, petId, showPhone, showEmail)
    }
  }

  private suspend fun linkIfFree(
      tagId: String,
      petId: String,
      showPhone: Boolean,
      showEmail: Boolean,
  ): Result<Unit> {
    // A TagWriter rewrites such tags; refuse here too rather than get a permission error.
    if (!PetTag.isValidId(tagId)) {
      return Result.failure(TagWriteException(TagWriteError.UNSUPPORTED))
    }
    val existing =
        petTagRepository.getTag(tagId).getOrElse {
          return Result.failure(it)
        }
    if (existing != null) return Result.failure(TagAlreadyLinkedException(tagId))
    return petTagRepository.linkTag(tagId, petId, showPhone, showEmail)
  }
}
