package dk.au.emilieweiss.mylittlelibrary.ui.friends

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.au.emilieweiss.mylittlelibrary.ui.components.AccountActions
import dk.au.emilieweiss.mylittlelibrary.ui.components.BookCover
import dk.au.emilieweiss.mylittlelibrary.ui.components.BorrowButton
import dk.au.emilieweiss.mylittlelibrary.ui.components.LabelChip
import dk.au.emilieweiss.mylittlelibrary.ui.components.LoanPeriodDialog
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendSearchScreen(
    onBackClick: () -> Unit,
    onBookClick: (ownerId: String, bookId: String) -> Unit,
    viewModel: FriendSearchViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var requestKey by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Søg i venners bøger") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tilbage")
                    }
                },
                actions = { AccountActions() }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = { Text("Søg efter titel eller forfatter") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            )
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                !state.hasFriends -> CenteredText(
                    "Ingen venner endnu"
                )
                state.results.isEmpty() -> CenteredText(
                    if (state.searchQuery.isBlank()) "Ingen bøger endnu"
                    else "Ingen resultater"
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.results, key = { "${it.friend.uid}/${it.book.id}" }) { result ->
                        ResultCard(
                            result,
                            onClick = { onBookClick(result.friend.uid, result.book.id) },
                            onRequestClick = { requestKey = "${result.friend.uid}/${result.book.id}" })
                    }
                }
            }
        }
    }

    state.results.firstOrNull { "${it.friend.uid}/${it.book.id}" == requestKey }?.let { result ->
        LoanPeriodDialog(
            bookTitle = result.book.title,
            onConfirm = { months ->
                viewModel.requestLoan(result, months)
                requestKey = null
            },
            onDismiss = { requestKey = null }
        )
    }
}

@Composable
private fun CenteredText(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ResultCard(result: FriendBookResult, onClick: () -> Unit, onRequestClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BookCover(book = result.book, modifier = Modifier.width(72.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    result.book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (result.book.author.isNotBlank()) {
                    Text(
                        result.book.author,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LabelChip(
                    text = result.friend.displayName,
                    containerColor = MaterialTheme.extendedColors.pink,
                    contentColor = MaterialTheme.extendedColors.onPink
                )
                BorrowButton(
                    disabledReason = result.disabledReason,
                    onClick = onRequestClick,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
