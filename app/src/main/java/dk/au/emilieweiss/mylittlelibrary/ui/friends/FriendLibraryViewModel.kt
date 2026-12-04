package dk.au.emilieweiss.mylittlelibrary.ui.friends

import androidx.lifecycle.SavedStateHandle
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FriendLibraryUiState(
    val friendName: String = "",
    val books: List<Book> = emptyList(),
    /** Id'er på bøger hvor man allerede har en ventende anmodning. */
    val requestedBookIds: Set<String> = emptySet(),
    val isLoading: Boolean = true,
    val error: String? = null
)

class FriendLibraryViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository = BookRepository(),
    private val friendRepository: FriendRepository = FriendRepository(),
    private val requestRepository: RequestRepository = RequestRepository()
) : ViewModel() {

    private val friendId: String = savedStateHandle["friendId"] ?: ""
    private var friend: User? = null
    private var sendingBookIds: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(FriendLibraryUiState())
    val uiState: StateFlow<FriendLibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                friend = friendRepository.getUser(friendId)
                _uiState.update { it.copy(friendName = friend?.displayName.orEmpty()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Navnet er kun pynt i toppen; bøgerne vises alligevel.
            }
        }
        viewModelScope.launch {
            bookRepository.getBooks(friendId)
                .catch { e ->
                    _uiState.update {
                        it.copy(isLoading = false, error = e.localizedMessage ?: "Noget gik galt")
                    }
                }
                .collect { books ->
                    _uiState.update { it.copy(books = books, isLoading = false, error = null) }
                }
        }
        viewModelScope.launch {
            requestRepository.getOutgoingRequests()
                .catch { /* Afsendelsen tjekker selv for dubletter. */ }
                .collect { requests ->
                    val ids = requests
                        .filter { it.ownerId == friendId && it.status == RequestStatus.PENDING }
                        .map { it.bookId }
                        .toSet()
                    _uiState.update { it.copy(requestedBookIds = ids) }
                }
        }
    }

    /** Årsagen til at bogen ikke kan lånes, eller null. */
    fun disabledReason(book: Book): String? =
        borrowDisabledReason(book, book.id in _uiState.value.requestedBookIds || book.id in sendingBookIds)

    fun requestLoan(book: Book, months: Int) {
        val owner = friend
        if (owner == null) {
            _uiState.update { it.copy(error = "Vennen kunne ikke findes.") }
            return
        }
        if (book.id in sendingBookIds) return
        sendingBookIds = sendingBookIds + book.id
        viewModelScope.launch {
            try {
                requestRepository.sendRequest(book, owner, months)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RequestException) {
                _uiState.update { it.copy(error = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Anmodningen kunne ikke sendes. Prøv igen.") }
            } finally {
                sendingBookIds = sendingBookIds - book.id
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

}
