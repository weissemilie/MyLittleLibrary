package dk.au.emilieweiss.mylittlelibrary.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/** Valg mellem 1 og 2 måneders låneperiode. */
@Composable
fun LoanPeriodOptions(selectedMonths: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.selectableGroup()) {
        listOf(1, 2).forEach { months ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = selectedMonths == months, onClick = { onSelect(months) }, role = Role.RadioButton)
            ) {
                RadioButton(selected = selectedMonths == months, onClick = null)
                Text(monthsLabel(months), modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp))
            }
        }
    }
}

/** Låneren vælger ønsket periode, før anmodningen sendes. */
@Composable
fun LoanPeriodDialog(
    bookTitle: String,
    onConfirm: (months: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var months by rememberSaveable { mutableIntStateOf(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Spørg om lån") },
        text = {
            Column {
                Text("Hvor længe vil du låne \"$bookTitle\"?")
                LoanPeriodOptions(selectedMonths = months, onSelect = { months = it })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(months) }) { Text("Send anmodning") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuller") } }
    )
}
