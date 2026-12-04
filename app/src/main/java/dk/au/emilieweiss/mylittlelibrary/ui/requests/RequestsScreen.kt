package dk.au.emilieweiss.mylittlelibrary.ui.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.au.emilieweiss.mylittlelibrary.data.model.BorrowRequest
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.ui.components.LoanPeriodOptions
import dk.au.emilieweiss.mylittlelibrary.ui.components.monthsLabel

/** Anmodninger der ikke er udleveret endnu: pending og accepted. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RequestsScreen(viewModel: RequestsViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var handOverRequest by remember { mutableStateOf<BorrowRequest?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Snackbar bruges kun når noget fejler.
    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Anmodninger") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Til mig") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Fra mig") })
            }
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                selectedTab == 0 -> {
                    val items = state.openIncoming.map { request ->
                        RequestItem(request, "Fra ${request.borrowerName}", outgoing = false) {
                            when (request.status) {
                                RequestStatus.ACCEPTED -> {
                                    CompactButton("Udlever bog") { handOverRequest = request }
                                    CompactOutlinedButton("Annuller") { viewModel.cancel(request) }
                                }
                                else -> {
                                    CompactButton("Accepter") { viewModel.accept(request) }
                                    CompactOutlinedButton("Afvis") { viewModel.decline(request) }
                                }
                            }
                        }
                    }
                    RequestList(items, "Ingen har bedt om at låne dine bøger lige nu.")
                }
                else -> {
                    val items = state.openOutgoing.map { request ->
                        RequestItem(request, "Til ${request.ownerName}", outgoing = true) {
                            CompactOutlinedButton("Annuller") { viewModel.cancel(request) }
                        }
                    }
                    RequestList(
                        items,
                        "Du har ikke bedt om at låne nogen bøger lige nu.\nSøg i dine venners bøger under Venner."
                    )
                }
            }
        }
    }

    handOverRequest?.let { request ->
        HandOverDialog(
            request = request,
            onConfirm = { months ->
                viewModel.handOver(request, months)
                handOverRequest = null
            },
            onDismiss = { handOverRequest = null }
        )
    }
}

@Composable
private fun RequestList(items: List<RequestItem>, emptyText: String) {
    if (items.isEmpty()) {
        EmptyText(emptyText)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(CardSpacing)
    ) {
        items(items, key = { it.key }) { RequestCard(it) }
    }
}

@Composable
private fun HandOverDialog(
    request: BorrowRequest,
    onConfirm: (months: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var months by rememberSaveable { mutableIntStateOf(request.requestedMonths.coerceIn(1, 2)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Udlever bog") },
        text = {
            Column {
                Text(
                    "${request.borrowerName} ønskede at låne \"${request.bookTitle}\" i " +
                        "${monthsLabel(request.requestedMonths)}. Bekræft eller vælg en anden periode."
                )
                LoanPeriodOptions(selectedMonths = months, onSelect = { months = it })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(months) }) { Text("Udlever bog") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuller") } }
    )
}
