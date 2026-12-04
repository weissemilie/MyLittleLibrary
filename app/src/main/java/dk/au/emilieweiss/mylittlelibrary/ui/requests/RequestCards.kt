package dk.au.emilieweiss.mylittlelibrary.ui.requests

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dk.au.emilieweiss.mylittlelibrary.data.model.Book
import dk.au.emilieweiss.mylittlelibrary.data.model.BorrowRequest
import dk.au.emilieweiss.mylittlelibrary.data.model.RequestStatus
import dk.au.emilieweiss.mylittlelibrary.ui.components.BookCover
import dk.au.emilieweiss.mylittlelibrary.ui.components.LabelChip
import dk.au.emilieweiss.mylittlelibrary.ui.components.dueText
import dk.au.emilieweiss.mylittlelibrary.ui.components.formatShortDay
import dk.au.emilieweiss.mylittlelibrary.ui.components.isOverdue
import dk.au.emilieweiss.mylittlelibrary.ui.components.monthsLabel
import dk.au.emilieweiss.mylittlelibrary.ui.theme.extendedColors

/** Et kort i en liste. [actions] er null når kortet ikke har knapper. */
internal class RequestItem(
    val request: BorrowRequest,
    val otherPerson: String,
    val outgoing: Boolean,
    val actions: (@Composable RowScope.() -> Unit)? = null
) {
    val key: String get() = "${if (outgoing) "out" else "in"}/${request.id}"
}

internal val CardSpacing: Dp = 10.dp

@Composable
internal fun EmptyText(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

/** Kompakt kort: forside, titel, navn + statuschip på én linje, lille tekst og knapper på én linje. */
@Composable
internal fun RequestCard(item: RequestItem) {
    val request = item.request
    val overdue = request.status == RequestStatus.HANDED_OVER && isOverdue(request.dueDate)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BookCover(
                book = Book(title = request.bookTitle, coverUrl = request.bookCoverUrl),
                modifier = Modifier.width(52.dp)
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    request.bookTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        item.otherPerson,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    StatusChip(request.status, overdue)
                }
                request.smallText().takeIf { it.isNotEmpty() }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (request.status == RequestStatus.HANDED_OVER && request.dueDate != null) {
                    Text(
                        dueText(request.dueDate),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
                item.actions?.let { actions ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) { actions() }
                }
            }
        }
    }
}

/** Lille tekst under navnet: ønsket periode og datoer. */
private fun BorrowRequest.smallText(): String = buildList {
    if (status == RequestStatus.PENDING || status == RequestStatus.ACCEPTED) {
        add("Ønsket periode: ${monthsLabel(requestedMonths)}")
    }
    if (RequestStatus.isFinished(status)) {
        handedOverAt?.let { add("Udleveret ${formatShortDay(it)}") }
        returnedAt?.let { add("Afleveret ${formatShortDay(it)}") }
    }
}.joinToString(" · ")

@Composable
internal fun StatusChip(status: String, overdue: Boolean) {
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

// Små knapper, så to knapper kan stå ved siden af hinanden på kortet.
private val CompactButtonPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)

@Composable
internal fun CompactButton(text: String, onClick: () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Button(onClick = onClick, contentPadding = CompactButtonPadding, modifier = Modifier.height(34.dp)) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
internal fun CompactOutlinedButton(text: String, onClick: () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        OutlinedButton(onClick = onClick, contentPadding = CompactButtonPadding, modifier = Modifier.height(34.dp)) {
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
