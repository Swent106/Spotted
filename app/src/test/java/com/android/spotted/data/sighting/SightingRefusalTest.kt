// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.sighting

import com.android.spotted.model.photo.NotAnImageException
import com.android.spotted.model.photo.PhotoTooNarrowException
import com.android.spotted.model.photo.PhotoTooSmallException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.ExecutionException
import org.junit.Assert.assertEquals
import org.junit.Test

class SightingRefusalTest {

  @Test
  fun firestoreErrors_areRefusalsOnlyWhenRetryingCantHelp() {
    val refusals =
        setOf(
            Code.PERMISSION_DENIED,
            Code.INVALID_ARGUMENT,
            Code.FAILED_PRECONDITION,
            Code.NOT_FOUND,
            Code.ALREADY_EXISTS,
            Code.OUT_OF_RANGE,
        )

    // OK is not an error: Firestore refuses to create an exception for it
    Code.entries
        .filter { it != Code.OK }
        .forEach { code ->
          assertEquals(
              code.name,
              code in refusals,
              isSightingRefusal(FirebaseFirestoreException("error", code)),
          )
        }
  }

  @Test
  fun aWrappedRefusal_isStillARefusal() {
    val wrapped = ExecutionException(FirebaseFirestoreException("denied", Code.PERMISSION_DENIED))

    assertEquals(true, isSightingRefusal(wrapped))
  }

  @Test
  fun aMissingOrInvalidPhoto_isARefusal_butANetworkErrorIsNot() {
    assertEquals(true, isSightingRefusal(FileNotFoundException("photo copy gone")))
    assertEquals(true, isSightingRefusal(NotAnImageException("file:///pending/s1.jpg")))
    // #687: sending a photo too small or too narrow again fails the same way
    assertEquals(true, isSightingRefusal(PhotoTooSmallException("file:///pending/s1.jpg", 40, 40)))
    assertEquals(
        true,
        isSightingRefusal(PhotoTooNarrowException("file:///pending/s1.jpg", 4000, 200)),
    )

    assertEquals(false, isSightingRefusal(IOException("offline")))
  }

  @Test
  fun anUnexpectedIllegalArgument_isNotARefusal_soTheSightingIsKept() {
    assertEquals(false, isSightingRefusal(IllegalArgumentException("bug somewhere")))
  }
}
