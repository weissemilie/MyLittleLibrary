package dk.au.emilieweiss.mylittlelibrary.data.repository

import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FirebaseFirestore
import dk.au.emilieweiss.mylittlelibrary.data.model.Book
import dk.au.emilieweiss.mylittlelibrary.data.model.BorrowRequest
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.data.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.ZonedDateTime
import java.util.Date

class RequestException(message: String) : Exception(message)

class RequestRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private val requests get() = firestore.collection("borrowRequests")

    private fun currentUid(): String =
        auth.currentUser?.uid ?: error("Ingen bruger er logget ind")

    private fun currentName(): String {
        val user = auth.currentUser
        return user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email.orEmpty()
    }

    private fun bookRef(ownerId: String, bookId: String): DocumentReference =
        firestore.collection("users").document(ownerId).collection("books").document(bookId)

    private fun clearedReservation(): Map<String, Any?> =
        mapOf("reservedFor" to null, "reservedForName" to null)

    private fun clearedLoan(): Map<String, Any?> =
        mapOf("lentTo" to null, "lentToName" to null, "lentDueDate" to null)

    fun getIncomingRequests(): Flow<List<BorrowRequest>> = requestsFlow("ownerId", currentUid())

    fun getOutgoingRequests(): Flow<List<BorrowRequest>> = requestsFlow("borrowerId", currentUid())

    // Kun ét where-felt, så der ikke kræves sammensatte indeks. Sorteringen sker i koden.
    private fun requestsFlow(field: String, uid: String): Flow<List<BorrowRequest>> = callbackFlow {
        val registration = requests.whereEqualTo(field, uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(
                    snapshot?.documents.orEmpty()
                        // Gamle eller ufuldstændige dokumenter, der ikke kan læses, springes over.
                        .mapNotNull { doc ->
                            try {
                                doc.toObject(BorrowRequest::class.java, ServerTimestampBehavior.ESTIMATE)
                            } catch (e: RuntimeException) {
                                Log.w("RequestRepository", "Springer anmodning ${doc.id} over: ${e.message}")
                                null
                            }
                        }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                )
            }
        awaitClose { registration.remove() }
    }

    /** Låneren opretter en anmodning på [book], som tilhører [owner]. */
    suspend fun sendRequest(book: Book, owner: User, months: Int) {
        val myUid = currentUid()
        if (owner.uid == myUid) throw RequestException("Du kan ikke låne din egen bog.")

        val fresh = bookRef(owner.uid, book.id).get().await()
        if (!fresh.exists()) throw RequestException("Bogen findes ikke længere.")
        if (fresh.getString("lentTo") != null) throw RequestException("Bogen er desværre udlånt lige nu.")
        if (fresh.getString("reservedFor") != null) throw RequestException("Bogen er desværre reserveret lige nu.")

        val mine = requests.whereEqualTo("borrowerId", myUid).get().await()
        val alreadyPending = mine.documents.any {
            it.getString("bookId") == book.id &&
                it.getString("ownerId") == owner.uid &&
                it.getString("status") == RequestStatus.PENDING
        }
        if (alreadyPending) throw RequestException("Du har allerede en ventende anmodning på denne bog.")

        requests.add(
            BorrowRequest(
                bookId = book.id,
                bookTitle = book.title,
                bookCoverUrl = book.coverUrl,
                ownerId = owner.uid,
                ownerName = owner.displayName,
                borrowerId = myUid,
                borrowerName = currentName(),
                status = RequestStatus.PENDING,
                requestedMonths = months.coerceIn(1, 2)
            )
        ).await()
    }

    /** Ejeren godkender: bogen reserveres, men er endnu ikke udlånt. */
    suspend fun acceptRequest(request: BorrowRequest) {
        requireOwner(request)
        requireStatus(request, RequestStatus.PENDING, "Anmodningen er allerede behandlet.")
        val book = bookRef(request.ownerId, request.bookId)
        val snapshot = book.get().await()
        if (!snapshot.exists()) throw RequestException("Bogen findes ikke længere.")
        if (snapshot.getString("lentTo") != null) throw RequestException("Bogen er allerede udlånt.")
        if (snapshot.getString("reservedFor") != null) throw RequestException("Bogen er allerede reserveret.")

        firestore.batch()
            .update(requests.document(request.id), "status", RequestStatus.ACCEPTED)
            .update(book, mapOf("reservedFor" to request.borrowerId, "reservedForName" to request.borrowerName))
            .commit().await()
    }

    suspend fun declineRequest(request: BorrowRequest) {
        requireOwner(request)
        requireStatus(request, RequestStatus.PENDING, "Anmodningen er allerede behandlet.")
        requests.document(request.id).update("status", RequestStatus.DECLINED).await()
    }

    /** Ejeren udleverer bogen med den aftalte periode. */
    suspend fun handOver(request: BorrowRequest, months: Int) {
        requireOwner(request)
        requireStatus(request, RequestStatus.ACCEPTED, "Kun godkendte anmodninger kan udleveres.")
        val book = bookRef(request.ownerId, request.bookId)
        val snapshot = book.get().await()
        if (!snapshot.exists()) throw RequestException("Bogen findes ikke længere.")
        // Gamle testdata kan have bogen udlånt til samme låner allerede.
        val lentTo = snapshot.getString("lentTo")
        if (lentTo != null && lentTo != request.borrowerId) throw RequestException("Bogen er allerede udlånt.")

        val agreed = months.coerceIn(1, 2)
        val now = ZonedDateTime.now()
        val dueDate = Timestamp(Date.from(now.plusMonths(agreed.toLong()).toInstant()))
        firestore.batch()
            .update(
                requests.document(request.id),
                mapOf(
                    "status" to RequestStatus.HANDED_OVER,
                    "agreedMonths" to agreed,
                    "handedOverAt" to Timestamp(Date.from(now.toInstant())),
                    "dueDate" to dueDate
                )
            )
            .update(
                book,
                mapOf<String, Any?>(
                    "lentTo" to request.borrowerId,
                    "lentToName" to request.borrowerName,
                    "lentDueDate" to dueDate
                ) + clearedReservation()
            )
            .commit().await()
    }

    /** Ejeren har fået bogen tilbage. */
    suspend fun markReturned(request: BorrowRequest) {
        requireOwner(request)
        requireStatus(request, RequestStatus.HANDED_OVER, "Bogen er ikke udleveret.")
        commitReturned(listOf(request.id), request.ownerId, request.bookId)
    }

    /** Bruges fra bogens detaljeskærm, hvor anmodningen ikke er kendt. */
    suspend fun markBookReturned(bookId: String) {
        val myUid = currentUid()
        val handedOver = requests.whereEqualTo("ownerId", myUid).get().await().documents.filter {
            it.getString("bookId") == bookId && it.getString("status") == RequestStatus.HANDED_OVER
        }
        commitReturned(handedOver.map { it.id }, myUid, bookId)
    }

    private suspend fun commitReturned(requestIds: List<String>, ownerId: String, bookId: String) {
        val book = bookRef(ownerId, bookId)
        val batch = firestore.batch()
        requestIds.forEach {
            batch.update(
                requests.document(it),
                mapOf("status" to RequestStatus.RETURNED, "returnedAt" to Timestamp.now())
            )
        }
        if (book.get().await().exists()) batch.update(book, clearedLoan() + clearedReservation())
        batch.commit().await()
    }

    /**
     * Låneren kan trække en ventende anmodning tilbage (den slettes). En godkendt anmodning kan
     * annulleres af både ejer og låner, så længe bogen ikke er udleveret; bogen er så ledig igen.
     */
    suspend fun cancelRequest(request: BorrowRequest) {
        val myUid = currentUid()
        when (request.status) {
            RequestStatus.PENDING -> {
                if (request.borrowerId != myUid) throw RequestException("Kun låneren kan annullere anmodningen.")
                requests.document(request.id).delete().await()
            }
            RequestStatus.ACCEPTED -> {
                if (myUid != request.ownerId && myUid != request.borrowerId) {
                    throw RequestException("Du kan ikke annullere denne anmodning.")
                }
                val book = bookRef(request.ownerId, request.bookId)
                val snapshot = book.get().await()
                val batch = firestore.batch()
                    .update(requests.document(request.id), "status", RequestStatus.CANCELLED)
                if (snapshot.exists()) {
                    val isOwner = myUid == request.ownerId
                    val reservedForBorrower = snapshot.getString("reservedFor") == request.borrowerId
                    // Gamle testdata kan have bogen markeret som udlånt, selvom den ikke er udleveret.
                    // Kun ejeren må skrive på bogen ud over at frigive en reservation (Firestore-regler).
                    val legacyLoan = isOwner && snapshot.getString("lentTo") == request.borrowerId
                    when {
                        legacyLoan -> batch.update(book, clearedLoan() + clearedReservation())
                        isOwner || reservedForBorrower -> batch.update(book, clearedReservation())
                    }
                }
                batch.commit().await()
            }
            else -> throw RequestException("Anmodningen kan ikke annulleres, efter bogen er udleveret.")
        }
    }

    private fun requireOwner(request: BorrowRequest) {
        if (request.ownerId != currentUid()) throw RequestException("Kun bogens ejer kan gøre det.")
    }

    private fun requireStatus(request: BorrowRequest, status: String, message: String) {
        if (request.status != status) throw RequestException(message)
    }
}
