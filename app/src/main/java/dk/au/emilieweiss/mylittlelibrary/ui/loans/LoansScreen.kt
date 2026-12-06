package dk.au.emilieweiss.mylittlelibrary.ui.loans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dk.au.emilieweiss.mylittlelibrary.ui.components.AccountActions
import dk.au.emilieweiss.mylittlelibrary.ui.requests.CardSpacing
import dk.au.emilieweiss.mylittlelibrary.ui.requests.CompactButton
import dk.au.emilieweiss.mylittlelibrary.ui.requests.EmptyText
import dk.au.emilieweiss.mylittlelibrary.ui.requests.RequestCard
import dk.au.emilieweiss.mylittlelibrary.ui.requests.RequestItem
import dk.au.emilieweiss.mylittlelibrary.ui.requests.RequestsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoansScreen(viewModel: RequestsViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Lån") }, actions = { AccountActions() }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Aktive") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Historik") })
            }
            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                selectedTab == 0 -> {
                    val lentOut = state.lentOut.map { request ->
                        RequestItem(request, "Lånt ud til ${request.borrowerName}", outgoing = false) {
                            CompactButton("Modtaget tilbage") { viewModel.markReturned(request) }
                        }
                    }
                    val borrowed = state.borrowed.map { request ->
                        RequestItem(request, "Lånt af ${request.ownerName}", outgoing = true)
                    }
                    if (lentOut.isEmpty() && borrowed.isEmpty()) {
                        EmptyText("Ingen aktive lån")
                    } else LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(CardSpacing)
                    ) {
                        section("Jeg har lånt ud", "Ingen udlånte bøger", lentOut)
                        section("Jeg har lånt", "Ingen lånte bøger", borrowed)
                    }
                }
                else -> {
                    val history = state.history.map {
                        val person = if (it.ownedByMe) "Lånt ud til ${it.request.borrowerName}"
                        else "Lånt af ${it.request.ownerName}"
                        RequestItem(it.request, person, outgoing = !it.ownedByMe)
                    }
                    if (history.isEmpty()) {
                        EmptyText("Ingen afsluttede lån")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(CardSpacing)
                        ) {
                            items(history, key = { it.key }) { RequestCard(it) }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    title: String,
    emptyText: String,
    items: List<RequestItem>
) {
    item(key = "header/$title") {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
    }
    if (items.isEmpty()) {
        item(key = "empty/$title") {
            Text(
                emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        items(items, key = { it.key }) { RequestCard(it) }
    }
}
