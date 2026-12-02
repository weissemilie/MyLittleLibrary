package dk.au.emilieweiss.mylittlelibrary.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dk.au.emilieweiss.mylittlelibrary.data.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FriendException(message: String) : Exception(message)

class FriendRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    private fun currentUid(): String =
        auth.currentUser?.uid ?: error("Ingen bruger er logget ind")

    private val friendships get() = firestore.collection("friendships")

    suspend fun findUserByEmail(email: String): User? {
        val normalized = AuthRepository.normalizeEmail(email)
        if (normalized.isEmpty()) return null
        return firestore.collection("users")
            .whereEqualTo("email", normalized)
            .limit(1)
            .get().await()
            .documents.firstOrNull()
            ?.toObject(User::class.java)
    }

    suspend fun getUser(uid: String): User? =
        firestore.collection("users").document(uid).get().await().toObject(User::class.java)

    /** Opretter et venskab og returnerer den nye ven. Kaster [FriendException] med dansk besked ved fejl. */
    suspend fun addFriend(email: String): User {
        val myUid = currentUid()
        if (email.isBlank()) throw FriendException("Skriv en email.")
        val friend = findUserByEmail(email)
            ?: throw FriendException("Vi kunne ikke finde en bruger med den email.")
        if (friend.uid == myUid) throw FriendException("Du kan ikke tilføje dig selv som ven.")

        val existing = friendships.whereArrayContains("users", myUid).get().await()
        val alreadyFriends = existing.documents.any {
            (it.get("users") as? List<*>)?.contains(friend.uid) == true
        }
        if (alreadyFriends) throw FriendException("Du er allerede venner med ${friend.displayName}.")

        friendships.add(
            mapOf(
                "users" to listOf(myUid, friend.uid),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        return friend
    }

    fun getFriends(): Flow<List<User>> {
        val myUid = currentUid()
        val friendUids: Flow<List<String>> = callbackFlow {
            val registration = friendships.whereArrayContains("users", myUid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(error)
                        return@addSnapshotListener
                    }
                    trySend(
                        snapshot?.documents.orEmpty().mapNotNull { doc ->
                            (doc.get("users") as? List<*>)
                                ?.filterIsInstance<String>()
                                ?.firstOrNull { it != myUid }
                        }.distinct()
                    )
                }
            awaitClose { registration.remove() }
        }
        return friendUids.map { uids ->
            coroutineScope {
                uids.map { uid -> async { getUser(uid) } }.awaitAll()
            }.filterNotNull().sortedBy { it.displayName.lowercase() }
        }
    }

    suspend fun removeFriend(friendUid: String) {
        val myUid = currentUid()
        val snapshot = friendships.whereArrayContains("users", myUid).get().await()
        snapshot.documents
            .filter { (it.get("users") as? List<*>)?.contains(friendUid) == true }
            .forEach { it.reference.delete().await() }
    }
}
