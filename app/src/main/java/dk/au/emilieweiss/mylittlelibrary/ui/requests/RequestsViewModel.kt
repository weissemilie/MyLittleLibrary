package dk.au.emilieweiss.mylittlelibrary.ui.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dk.au.emilieweiss.mylittlelibrary.data.model.BorrowRequest
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.data.repository.RequestException
import dk.au.emilieweiss.mylittlelibrary.data.repository.RequestRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** En afsluttet anmodning i historikken. [ownedByMe] er true hvis jeg lånte bogen ud. */
data class HistoryEntry(val request: BorrowRequest, val ownedByMe: Boolean)

data class RequestsUiState(
    val incoming: List<BorrowRequest> = emptyList(),
    val outgoing: List<BorrowRequest> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
) {
    /** Bruges til badgen på Lån i bundbjælken. */
    val pendingIncomingCount: Int get() = incoming.count { it.status == RequestStatus.PENDING }

    /** Anmodninger der ikke er udleveret endnu (fanen Anmodninger). */
    val openIncoming: List<BorrowRequest> get() = incoming.filter { RequestStatus.isOpenRequest(it.status) }
    val openOutgoing: List<BorrowRequest> get() = outgoing.filter { RequestStatus.isOpenRequest(it.status) }

    /** Udleverede lån, med de forfaldne først (tidligste afleveringsdato øverst). */
    val lentOut: List<BorrowRequest>
        get() = incoming.filter { it.status == RequestStatus.HANDED_OVER }.sortedBy(::dueMillis)
    val borrowed: List<BorrowRequest>
        get() = outgoing.filter { it.status == RequestStatus.HANDED_OVER }.sortedBy(::dueMillis)

    val history: List<HistoryEntry>
        get() = (incoming.filter { RequestStatus.isFinished(it.status) }.map { HistoryEntry(it, true) } +
            outgoing.filter { RequestStatus.isFinished(it.status) }.map { HistoryEntry(it, false) })
            .sortedByDescending { entry ->
                val r = entry.request
                (r.returnedAt ?: r.handedOverAt ?: r.createdAt)?.toDate()?.time ?: 0L
            }
}

private fun dueMillis(request: BorrowRequest): Long = request.dueDate?.toDate()?.time ?: Long.MAX_VALUE

class RequestsViewModel(
    private val repository: RequestRepository = RequestRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(RequestsUiState())
    val uiState: StateFlow<RequestsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getIncomingRequests()
                .catch { e -> fail(e) }
                .collect { list -> _uiState.update { it.copy(incoming = list, isLoading = false) } }
        }
        viewModelScope.launch {
            repository.getOutgoingRequests()
                .catch { e -> fail(e) }
                .collect { list -> _uiState.update { it.copy(outgoing = list, isLoading = false) } }
        }
    }

    // Listerne opdateres live, så handlinger giver kun feedback når de fejler.
    fun accept(request: BorrowRequest) = act { repository.acceptRequest(request) }

    fun decline(request: BorrowRequest) = act { repository.declineRequest(request) }

    fun handOver(request: BorrowRequest, months: Int) = act { repository.handOver(request, months) }

    fun markReturned(request: BorrowRequest) = act { repository.markReturned(request) }

    fun cancel(request: BorrowRequest) = act { repository.cancelRequest(request) }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun fail(e: Throwable) {
        _uiState.update { it.copy(isLoading = false, error = e.localizedMessage ?: "Noget gik galt") }
    }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: RequestException) {
                _uiState.update { it.copy(error = e.message) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Noget gik galt. Prøv igen.") }
            }
        }
    }
}
