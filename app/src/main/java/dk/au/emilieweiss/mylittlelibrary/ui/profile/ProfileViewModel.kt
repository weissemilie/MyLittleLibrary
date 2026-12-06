package dk.au.emilieweiss.mylittlelibrary.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dk.au.emilieweiss.mylittlelibrary.data.model.BorrowRequest
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.data.repository.AuthRepository
import dk.au.emilieweiss.mylittlelibrary.data.repository.BookRepository
import dk.au.emilieweiss.mylittlelibrary.data.repository.FriendRepository
import dk.au.emilieweiss.mylittlelibrary.data.repository.RequestRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val name: String = "",
    val email: String = "",
    val bookCount: Int = 0,
    val friendCount: Int = 0,
    val lentOutCount: Int = 0,
    val borrowedCount: Int = 0,
    val error: String? = null
)

class ProfileViewModel(
    authRepository: AuthRepository = AuthRepository(),
    bookRepository: BookRepository = BookRepository(),
    friendRepository: FriendRepository = FriendRepository(),
    requestRepository: RequestRepository = RequestRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            name = authRepository.currentUser?.displayName.orEmpty(),
            email = authRepository.currentUser?.email.orEmpty()
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            bookRepository.getBooks()
                .catch { fail() }
                .collect { books -> _uiState.update { it.copy(bookCount = books.size) } }
        }
        viewModelScope.launch {
            friendRepository.getFriendCount()
                .catch { fail() }
                .collect { count -> _uiState.update { it.copy(friendCount = count) } }
        }
        viewModelScope.launch {
            requestRepository.getIncomingRequests()
                .catch { fail() }
                .collect { requests -> _uiState.update { it.copy(lentOutCount = requests.countCompletedLoans()) } }
        }
        viewModelScope.launch {
            requestRepository.getOutgoingRequests()
                .catch { fail() }
                .collect { requests -> _uiState.update { it.copy(borrowedCount = requests.countCompletedLoans()) } }
        }
    }

    private fun List<BorrowRequest>.countCompletedLoans(): Int =
        count { it.status == RequestStatus.HANDED_OVER || it.status == RequestStatus.RETURNED }

    private fun fail() {
        _uiState.update { it.copy(error = "Tal kunne ikke hentes") }
    }
}
