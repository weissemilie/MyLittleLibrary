package dk.au.emilieweiss.mylittlelibrary.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.au.emilieweiss.mylittlelibrary.ui.components.AccountActions
import dk.au.emilieweiss.mylittlelibrary.ui.components.BookCover
import dk.au.emilieweiss.mylittlelibrary.ui.components.BorrowButton
import dk.au.emilieweiss.mylittlelibrary.ui.components.LoanPeriodDialog
import dk.au.emilieweiss.mylittlelibrary.ui.components.dueText
import dk.au.emilieweiss.mylittlelibrary.ui.components.isOverdue
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    onBackClick: () -> Unit,
    viewModel: BookDetailViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showLoanDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted) onBackClick()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bog") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.extendedColors.skyBlue,
                    titleContentColor = MaterialTheme.extendedColors.onSkyBlue,
                    navigationIconContentColor = MaterialTheme.extendedColors.onSkyBlue,
                    actionIconContentColor = MaterialTheme.extendedColors.onSkyBlue
                ),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tilbage")
                    }
                },
                actions = {
                    if (state.book != null && state.isOwner) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Slet bog")
                        }
                    }
                    AccountActions()
                }
            )
        }
    ) { innerPadding ->
        val book = state.book
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                CircularProgressIndicator()
            }
            book == null -> Box(Modifier.fillMaxSize().padding(innerPadding), Alignment.Center) {
                Text(state.error ?: "Bogen blev ikke fundet")
            }
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = MaterialTheme.extendedColors.skyBlue,
                    contentColor = MaterialTheme.extendedColors.onSkyBlue,
                    shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 28.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            shadowElevation = 8.dp,
                            modifier = Modifier.width(180.dp)
                        ) {
                            BookCover(book = book, modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            book.title,
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DetailRow("Forfatter", book.author.ifBlank { "Ukendt" })
                    DetailRow("ISBN", book.isbn.ifBlank { "Ikke angivet" })
                    DetailRow("Forlag", book.publisher.ifBlank { "Ikke angivet" })
                    DetailRow("Antal sider", book.numberOfPages?.toString() ?: "Ikke angivet")
                    DetailRow("Beskrivelse", book.description.ifBlank { "Ingen beskrivelse" })
                    if (state.isOwner) {
                        DetailRow(
                            "Status",
                            when {
                                book.lentTo != null ->
                                    "Udlånt til ${book.lentToName?.takeIf { it.isNotBlank() } ?: "en ven"}"
                                book.reservedFor != null ->
                                    "Reserveret til ${book.reservedForName?.takeIf { it.isNotBlank() } ?: "en ven"}"
                                else -> "Hjemme"
                            }
                        )
                        if (book.lentTo != null) {
                            book.lentDueDate?.let { due ->
                                Text(
                                    dueText(due),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (isOverdue(due)) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Button(onClick = viewModel::markReturned) { Text("Modtaget tilbage") }
                        }
                    } else {
                        DetailRow(
                            "Status",
                            when {
                                book.lentTo != null -> "Udlånt"
                                book.reservedFor != null -> "Reserveret"
                                else -> "Ledig"
                            }
                        )
                        BorrowButton(
                            disabledReason = state.loanBlockedReason,
                            onClick = { showLoanDialog = true }
                        )
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (showLoanDialog) {
        LoanPeriodDialog(
            bookTitle = state.book?.title.orEmpty(),
            onConfirm = { months ->
                viewModel.requestLoan(months)
                showLoanDialog = false
            },
            onDismiss = { showLoanDialog = false }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Slet bog") },
            text = { Text("Slet \"${state.book?.title.orEmpty()}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteBook()
                }) { Text("Slet", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text("Annuller") } }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
