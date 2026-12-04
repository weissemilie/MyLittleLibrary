package dk.au.emilieweiss.mylittlelibrary.ui.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dk.au.emilieweiss.mylittlelibrary.data.model.Book
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.data.model.User
import dk.au.emilieweiss.mylittlelibrary.data.repository.BookRepository
import dk.au.emilieweiss.mylittlelibrary.data.repository.FriendRepository
import dk.au.emilieweiss.mylittlelibrary.data.repository.RequestException
import dk.au.emilieweiss.mylittlelibrary.data.repository.RequestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FriendBookResult(
    val book: Book,
    val friend: User,
    /** Sat når bogen ikke kan lånes lige nu. */
    val disabledReason: String?
)

data class FriendSearchUiState(
    val results: List<FriendBookResult> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val hasFriends: Boolean = true,
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FriendSearchViewModel(
    private val friendRepository: FriendRepository = FriendRepository(),
    private val bookRepository: BookRepository = BookRepository(),
    private val requestRepository: RequestRepository = RequestRepository()
) : ViewModel() {

    private var friends: List<User> = emptyList()
    private var allBooks: List<Pair<User, Book>> = emptyList()
    private var requestedKeys: Set<String> = emptySet()
    private var sendingKeys: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(FriendSearchUiState())
    val uiState: StateFlow<FriendSearchUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            friendRepository.getFriends()
                .flatMapLatest { list ->
                    friends = list
                    friendsBooks(list)
                }
                .catch { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.localizedMessage ?: "Noget gik galt") }
                }
                .collect { books ->
                    allBooks = books
                    publish(loaded = true)
                }
        }
        viewModelScope.launch {
            requestRepository.getOutgoingRequests()
                .catch { /* Uden anmodninger kan knapperne stadig bruges; selve afsendelsen tjekker igen. */ }
                .collect { requests ->
                    requestedKeys = requests
                        .filter { it.status == RequestStatus.PENDING }
                        .map { bookKey(it.ownerId, it.bookId) }
                        .toSet()
                    publish()
                }
        }
    }

    private fun friendsBooks(list: List<User>): Flow<List<Pair<User, Book>>> {
        if (list.isEmpty()) return flowOf(emptyList())
        return combine(
            list.map { friend ->
                bookRepository.getBooks(friend.uid)
                    .map { books -> books.map { friend to it } }
                    // En ven hvis bøger ikke kan læses, må ikke ødelægge søgningen hos de andre.
                    .catch { emit(emptyList()) }
            }
        ) { lists -> lists.toList().flatten() }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        publish()
    }

    fun requestLoan(result: FriendBookResult, months: Int) {
        val key = bookKey(result.friend.uid, result.book.id)
        if (key in sendingKeys) return
        sendingKeys = sendingKeys + key
        publish()
        viewModelScope.launch {
            try {
                requestRepository.sendRequest(result.book, result.friend, months)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RequestException) {
                _uiState.update { it.copy(error = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Anmodningen kunne ikke sendes. Prøv igen.") }
            } finally {
                sendingKeys = sendingKeys - key
                publish()
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun publish(loaded: Boolean = false) {
        _uiState.update { state ->
            val q = state.searchQuery.trim()
            val results = allBooks
                .filter { (_, book) ->
                    q.isEmpty() ||
                        book.title.contains(q, ignoreCase = true) ||
                        book.author.contains(q, ignoreCase = true)
                }
                .sortedBy { (_, book) -> book.title.lowercase() }
                .map { (friend, book) ->
                    val key = bookKey(friend.uid, book.id)
                    FriendBookResult(book, friend, borrowDisabledReason(book, key in requestedKeys || key in sendingKeys))
                }
            state.copy(
                results = results,
                hasFriends = friends.isNotEmpty(),
                isLoading = state.isLoading && !loaded
            )
        }
    }
}
