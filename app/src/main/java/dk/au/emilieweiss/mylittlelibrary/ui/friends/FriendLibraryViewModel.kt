package dk.au.emilieweiss.mylittlelibrary.ui.friends

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dk.au.emilieweiss.mylittlelibrary.data.model.Book
import dk.au.emilieweiss.mylittlelibrary.data.repository.BookRepository
import dk.au.emilieweiss.mylittlelibrary.data.repository.FriendRepository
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
    val isLoading: Boolean = true,
    val error: String? = null
)

class FriendLibraryViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val bookRepository: BookRepository = BookRepository(),
    private val friendRepository: FriendRepository = FriendRepository()
) : ViewModel() {

    private val friendId: String = savedStateHandle["friendId"] ?: ""

    private val _uiState = MutableStateFlow(FriendLibraryUiState())
    val uiState: StateFlow<FriendLibraryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val friend = friendRepository.getUser(friendId)
                _uiState.update { it.copy(friendName = friend?.displayName.orEmpty()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it }
            }
        }
        viewModelScope.launch {
            bookRepository.getBooks(friendId)
                .catch { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.localizedMessage ?: "Noget gik galt") }
                }
                .collect { books ->
                    _uiState.update { it.copy(books = books, isLoading = false, error = null) }
                }
        }
    }
}
