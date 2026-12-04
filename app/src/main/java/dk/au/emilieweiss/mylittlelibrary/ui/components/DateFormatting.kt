package dk.au.emilieweiss.mylittlelibrary.ui.components

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val danish: Locale = Locale.forLanguageTag("da-DK")

private fun Timestamp.toLocalDate(): LocalDate =
    toDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate()

/** "3. februar", med årstal hvis det ikke er i år. */
fun formatDay(timestamp: Timestamp): String {
    val date = timestamp.toLocalDate()
    val pattern = if (date.year == LocalDate.now().year) "d. MMMM" else "d. MMMM yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, danish))
}

/** "3. feb. 2026" til historikken. */
fun formatShortDay(timestamp: Timestamp): String =
    timestamp.toLocalDate().format(DateTimeFormatter.ofPattern("d. MMM yyyy", danish))

fun dueText(dueDate: Timestamp): String = "Afleveres senest ${formatDay(dueDate)}"

/** Forfalden fra dagen efter afleveringsdatoen. */
fun isOverdue(dueDate: Timestamp?): Boolean =
    dueDate != null && dueDate.toLocalDate().isBefore(LocalDate.now())

fun monthsLabel(months: Int): String = if (months == 1) "1 måned" else "$months måneder"
