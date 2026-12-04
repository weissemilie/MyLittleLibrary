package dk.au.emilieweiss.mylittlelibrary.ui.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.au.emilieweiss.mylittlelibrary.data.model.Book
import dk.au.emilieweiss.mylittlelibrary.data.model.BorrowRequest
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.ui.components.BookCover
import dk.au.emilieweiss.mylittlelibrary.ui.components.LabelChip
import dk.au.emilieweiss.mylittlelibrary.ui.components.LoanPeriodOptions
import dk.au.emilieweiss.mylittlelibrary.ui.components.dueText
import dk.au.emilieweiss.mylittlelibrary.ui.components.formatShortDay
import dk.au.emilieweiss.mylittlelibrary.ui.components.isOverdue
import dk.au.emilieweiss.mylittlelibrary.ui.components.monthsLabel
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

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
        topBar = { TopAppBar(title = { Text("Lån") }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Til mig") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Fra mig") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Historik") })
            }
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                selectedTab == 0 -> RequestList(
                    items = state.activeIncoming.map { RequestItem(it, "Fra ${it.borrowerName}", outgoing = false) },
                    emptyText = "Ingen har bedt om at låne dine bøger lige nu."
                ) { request ->
                    // Row/Column i stedet for FlowRow: FlowRow er eksperimentel, og signaturen er ændret
                    // mellem den Compose-version appen kompileres mod og den der kører.
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        when (request.status) {
                            RequestStatus.PENDING -> {
                                Button(onClick = { viewModel.accept(request) }) { Text("Accepter") }
                                OutlinedButton(onClick = { viewModel.decline(request) }) { Text("Afvis") }
                            }
                            RequestStatus.ACCEPTED -> {
                                Button(onClick = { handOverRequest = request }) { Text("Udlever bog") }
                                OutlinedButton(onClick = { viewModel.cancel(request) }) { Text("Annuller") }
                            }
                            RequestStatus.HANDED_OVER ->
                                Button(onClick = { viewModel.markReturned(request) }) { Text("Modtaget tilbage") }
                        }
                    }
                }
                selectedTab == 1 -> RequestList(
                    items = state.activeOutgoing.map { RequestItem(it, "Til ${it.ownerName}", outgoing = true) },
                    emptyText = "Du har ikke bedt om at låne nogen bøger lige nu.\nSøg i dine venners bøger under Venner."
                ) { request ->
                    if (request.status == RequestStatus.PENDING || request.status == RequestStatus.ACCEPTED) {
                        OutlinedButton(
                            onClick = { viewModel.cancel(request) },
                            modifier = Modifier.padding(top = 4.dp)
                        ) { Text("Annuller") }
                    }
                }
                else -> RequestList(
                    items = state.history.map {
                        val other = if (it.ownedByMe) "Lånt ud til ${it.request.borrowerName}"
                        else "Lånt af ${it.request.ownerName}"
                        RequestItem(it.request, other, outgoing = !it.ownedByMe)
                    },
                    emptyText = "Der er ingen afsluttede lån endnu."
                )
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

private data class RequestItem(val request: BorrowRequest, val otherPerson: String, val outgoing: Boolean)

@Composable
private fun RequestList(
    items: List<RequestItem>,
    emptyText: String,
    actions: @Composable (BorrowRequest) -> Unit = {}
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(emptyText, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { "${if (it.outgoing) "out" else "in"}/${it.request.id}" }) { item ->
            RequestCard(item.request, item.otherPerson, actions)
        }
    }
}

@Composable
private fun RequestCard(
    request: BorrowRequest,
    otherPerson: String,
    actions: @Composable (BorrowRequest) -> Unit
) {
    val overdue = request.status == RequestStatus.HANDED_OVER && isOverdue(request.dueDate)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BookCover(
                book = Book(title = request.bookTitle, coverUrl = request.bookCoverUrl),
                modifier = Modifier.width(64.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    request.bookTitle,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    otherPerson,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusChip(request.status, overdue)
                request.detailLines().forEach { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (request.status == RequestStatus.HANDED_OVER && request.dueDate != null) {
                    Text(
                        dueText(request.dueDate),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
                actions(request)
            }
        }
    }
}

/** Små tekstlinjer under kortet: ønsket periode og datoer. */
private fun BorrowRequest.detailLines(): List<String> = buildList {
    if (status == RequestStatus.PENDING) add("Ønsket periode: ${monthsLabel(requestedMonths)}")
    if (status == RequestStatus.ACCEPTED) add("Godkendt – aftalt periode: ${monthsLabel(requestedMonths)}")
    handedOverAt?.takeIf { RequestStatus.isFinished(status) }?.let { add("Udleveret ${formatShortDay(it)}") }
    returnedAt?.let { add("Afleveret ${formatShortDay(it)}") }
}

@Composable
private fun StatusChip(status: String, overdue: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val (label, container, content) = when {
        overdue -> Triple("Forfalden", scheme.errorContainer, scheme.onErrorContainer)
        status == RequestStatus.ACCEPTED -> Triple("Godkendt", scheme.secondary, scheme.onSecondary)
        status == RequestStatus.HANDED_OVER -> Triple("Udlånt", scheme.tertiary, scheme.onTertiary)
        status == RequestStatus.RETURNED -> Triple("Afleveret", scheme.surfaceVariant, scheme.onSurfaceVariant)
        status == RequestStatus.DECLINED -> Triple("Afvist", scheme.surfaceVariant, scheme.onSurfaceVariant)
        status == RequestStatus.CANCELLED -> Triple("Annulleret", scheme.surfaceVariant, scheme.onSurfaceVariant)
        else -> Triple("Afventer", MaterialTheme.extendedColors.pink, MaterialTheme.extendedColors.onPink)
    }
    LabelChip(text = label, containerColor = container, contentColor = content)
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
