// Portions of this code were generated with the help of Claude (Anthropic).
package com.android.spotted.data.moderation

import com.android.spotted.data.sync.WriteRejectionReporterDefault
import com.android.spotted.data.sync.startWrite
import com.android.spotted.model.moderation.ReportRepository
import com.android.spotted.model.moderation.UserReport
import com.android.spotted.model.sync.WriteKind
import com.android.spotted.model.sync.WriteRejectionReporter
import com.google.firebase.firestore.FirebaseFirestore

/**
 * [ReportRepository] storing each report in `reports/{reporterId_targetId}`. The Firestore rules
 * only let a signed-in user create a report as themselves, about someone else, and only once per
 * target (a second one would overwrite the first, which is denied); nobody can read, change or
 * delete one from the app.
 *
 * [report] returns once the phone has the report (see [startWrite]): a refusal, such as a second
 * report of the same target, goes to [rejections].
 */
class ReportRepositoryFirestore(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val rejections: WriteRejectionReporter = WriteRejectionReporterDefault.shared,
) : ReportRepository {

  private val reports = firestore.collection(REPORTS_COLLECTION)

  override suspend fun report(report: UserReport): Result<Unit> {
    if (report.reporterId == report.reportedUserId) {
      return Result.failure(IllegalArgumentException("A user can't report themselves"))
    }
    return startWrite(rejections, reports.document(idOf(report)), WriteKind.REPORT) {
      it.set(toDocument(report))
    }
  }

  private fun idOf(report: UserReport) = "${report.reporterId}_${report.targetId}"

  private fun toDocument(report: UserReport): Map<String, Any> =
      mapOf(
          "reporterId" to report.reporterId,
          "reportedUserId" to report.reportedUserId,
          "targetId" to report.targetId,
          "reason" to report.reason.name,
          "createdAtMillis" to report.createdAtMillis,
      )

  private companion object {
    const val REPORTS_COLLECTION = "reports"
  }
}
