package dk.au.emilieweiss.mylittlelibrary.ui.friends

import dk.au.emilieweiss.mylittlelibrary.data.model.Book

fun bookKey(ownerId: String, bookId: String) = "$ownerId/$bookId"

fun borrowDisabledReason(book: Book, hasRequest: Boolean): String? = when {
    book.lentTo != null -> "Udlånt"
    book.reservedFor != null -> "Reserveret"
    hasRequest -> "Allerede anmodet"
    else -> null
}
