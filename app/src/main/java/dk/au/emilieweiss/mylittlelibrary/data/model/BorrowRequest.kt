package dk.au.emilieweiss.mylittlelibrary.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

object RequestStatus {
    const val PENDING = "pending"
    const val ACCEPTED = "accepted"
    const val HANDED_OVER = "handedOver"
    const val RETURNED = "returned"
    const val DECLINED = "declined"
    const val CANCELLED = "cancelled"

    fun isFinished(status: String) = status == RETURNED || status == DECLINED || status == CANCELLED

    fun isOpenRequest(status: String) = !isFinished(status) && status != HANDED_OVER
}

data class BorrowRequest(
    @DocumentId val id: String = "",
    val bookId: String = "",
    val bookTitle: String = "",
    val bookCoverUrl: String = "",
    val ownerId: String = "",
    val ownerName: String = "",
    val borrowerId: String = "",
    val borrowerName: String = "",
    val status: String = RequestStatus.PENDING,
    val requestedMonths: Int = 1,
    val agreedMonths: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    val handedOverAt: Timestamp? = null,
    val dueDate: Timestamp? = null,
    val returnedAt: Timestamp? = null
)
