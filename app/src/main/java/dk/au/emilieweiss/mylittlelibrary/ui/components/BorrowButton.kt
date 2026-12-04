package dk.au.emilieweiss.mylittlelibrary.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** "Spørg om lån". Er [disabledReason] sat, er knappen deaktiveret og årsagen vises under den. */
@Composable
fun BorrowButton(
    disabledReason: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Button(onClick = onClick, enabled = disabledReason == null) { Text("Spørg om lån") }
        disabledReason?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
