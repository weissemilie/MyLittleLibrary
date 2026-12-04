package dk.au.emilieweiss.mylittlelibrary.ui.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.au.emilieweiss.mylittlelibrary.ui.components.BookCard
import dk.au.emilieweiss.mylittlelibrary.ui.components.BorrowButton
import dk.au.emilieweiss.mylittlelibrary.ui.components.LoanPeriodDialog
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendLibraryScreen(
    onBackClick: () -> Unit,
    viewModel: FriendLibraryViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var selectedBookId by rememberSaveable { mutableStateOf<String?>(null) }
    var periodBookId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error, state.books) {
        // Indlæsningsfejl vises midt på skærmen; fejl ved afsendelse vises som besked.
        if (state.error != null && state.books.isNotEmpty()) {
            snackbarHostState.showSnackbar(state.error.orEmpty())
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(state.friendName.ifBlank { "Vens bibliotek" }) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.extendedColors.pink,
                    titleContentColor = MaterialTheme.extendedColors.onPink,
                    navigationIconContentColor = MaterialTheme.extendedColors.onPink
                ),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tilbage")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize().padding(innerPadding)) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.error != null -> Text(
                    state.error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )
                state.books.isEmpty() -> Text(
                    "Der er ingen bøger i dette bibliotek endnu.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(state.books, key = { it.id }) { book ->
                        // Skrivebeskyttet: ingen redigering eller sletning, kun anmodning om lån.
                        BookCard(book = book, onClick = { selectedBookId = book.id }, showLentTo = false)
                    }
                }
            }
        }
    }

    state.books.firstOrNull { it.id == selectedBookId }?.let { book ->
        AlertDialog(
            onDismissRequest = { selectedBookId = null },
            title = { Text(book.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (book.author.isNotBlank()) {
                        Text(book.author, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BorrowButton(
                        disabledReason = viewModel.disabledReason(book),
                        onClick = {
                            periodBookId = book.id
                            selectedBookId = null
                        }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { selectedBookId = null }) { Text("Luk") } }
        )
    }

    state.books.firstOrNull { it.id == periodBookId }?.let { book ->
        LoanPeriodDialog(
            bookTitle = book.title,
            onConfirm = { months ->
                viewModel.requestLoan(book, months)
                periodBookId = null
            },
            onDismiss = { periodBookId = null }
        )
    }
}
