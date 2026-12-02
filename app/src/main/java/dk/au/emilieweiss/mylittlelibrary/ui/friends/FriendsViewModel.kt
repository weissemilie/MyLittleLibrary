package dk.au.emilieweiss.mylittlelibrary.ui.friends

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dk.au.emilieweiss.mylittlelibrary.data.model.User
import dk.au.emilieweiss.mylittlelibrary.data.repository.FriendException
import dk.au.emilieweiss.mylittlelibrary.data.repository.FriendRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FriendsUiState(
    val friends: List<User> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val message: String? = null,
    val isAdding: Boolean = false
)

class FriendsViewModel(
    private val repository: FriendRepository = FriendRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(FriendsUiState())
    val uiState: StateFlow<FriendsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getFriends()
                .catch { e ->
                    _uiState.update { it.copy(isLoading = false, error = e.localizedMessage ?: "Noget gik galt") }
                }
                .collect { friends ->
                    _uiState.update { it.copy(friends = friends, isLoading = false) }
                }
        }
    }

    fun addFriend(email: String, onSuccess: () -> Unit = {}) {
        if (_uiState.value.isAdding) return
        _uiState.update { it.copy(isAdding = true, error = null, message = null) }
        viewModelScope.launch {
            try {
                val friend = repository.addFriend(email)
                _uiState.update {
                    it.copy(isAdding = false, message = "${friend.displayName} er nu din ven")
                }
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FriendException) {
                _uiState.update { it.copy(isAdding = false, error = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isAdding = false, error = "Noget gik galt. Prøv igen.") }
            }
        }
    }

    fun removeFriend(friend: User) {
        viewModelScope.launch {
            try {
                repository.removeFriend(friend.uid)
                _uiState.update { it.copy(message = "${friend.displayName} er fjernet fra dine venner") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Vennen kunne ikke fjernes. Prøv igen.") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }
}
