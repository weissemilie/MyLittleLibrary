package dk.au.emilieweiss.mylittlelibrary.ui.library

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
import dk.au.emilieweiss.mylittlelibrary.ui.friends.borrowDisabledReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookDetailUiState(
    val book: Book? = null,
    val isOwner: Boolean = true,
    val hasRequest: Boolean = false,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isDeleted: Boolean = false
) {
    val loanBlockedReason: String?
        get() = book?.let { borrowDisabledReason(it, hasRequest) }
}

class BookDetailViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: BookRepository = BookRepository(),
    private val requestRepository: RequestRepository = RequestRepository(),
    private val friendRepository: FriendRepository = FriendRepository()
) : ViewModel() {

    private val bookId: String = savedStateHandle["bookId"] ?: ""
    private val ownerId: String = savedStateHandle["ownerId"] ?: ""
    private val isOwner: Boolean = ownerId == repository.currentUserId
    private var owner: User? = null

    private val _uiState = MutableStateFlow(BookDetailUiState(isOwner = isOwner))
    val uiState: StateFlow<BookDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getBook(bookId, ownerId)
                .catch { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.localizedMessage ?: "Noget gik galt") }
                }
                .collect { book ->
                    _uiState.update { it.copy(book = book, isLoading = false) }
                }
        }
        if (!isOwner) {
            viewModelScope.launch {
                try {
                    owner = friendRepository.getUser(ownerId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update { it }
                }
            }
            viewModelScope.launch {
                requestRepository.getOutgoingRequests()
                    .catch { _uiState.update { it } }
                    .collect { requests ->
                        val requested = requests.any {
                            it.ownerId == ownerId && it.bookId == bookId && it.status == RequestStatus.PENDING
                        }
                        _uiState.update { it.copy(hasRequest = requested) }
                    }
            }
        }
    }

    fun requestLoan(months: Int) {
        val book = _uiState.value.book ?: return
        val bookOwner = owner
        if (bookOwner == null) {
            _uiState.update { it.copy(error = "Ejeren blev ikke fundet") }
            return
        }
        _uiState.update { it.copy(hasRequest = true, error = null) }
        viewModelScope.launch {
            try {
                requestRepository.sendRequest(book, bookOwner, months)
            } catch (e: CancellationException) {
                throw e
            } catch (e: RequestException) {
                _uiState.update { it.copy(hasRequest = false, error = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(hasRequest = false, error = "Anmodningen mislykkedes") }
            }
        }
    }

    fun deleteBook() {
        if (!isOwner) return
        viewModelScope.launch {
            try {
                repository.deleteBook(bookId)
                _uiState.update { it.copy(isDeleted = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage ?: "Noget gik galt") }
            }
        }
    }

    fun markReturned() {
        if (!isOwner) return
        viewModelScope.launch {
            try {
                requestRepository.markBookReturned(bookId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.localizedMessage ?: "Noget gik galt") }
            }
        }
    }
}
