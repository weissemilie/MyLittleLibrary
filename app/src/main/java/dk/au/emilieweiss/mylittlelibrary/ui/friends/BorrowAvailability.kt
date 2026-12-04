package dk.au.emilieweiss.mylittlelibrary.ui.friends

import dk.au.emilieweiss.mylittlelibrary.data.model.Book

/** Nøgle der identificerer en bog hos en ejer. */
fun bookKey(ownerId: String, bookId: String) = "$ownerId/$bookId"

/** Årsagen til at man ikke kan låne bogen, eller null hvis man kan. */
fun borrowDisabledReason(book: Book, hasRequest: Boolean): String? = when {
    book.lentTo != null -> "Bogen er udlånt lige nu."
    book.reservedFor != null -> "Bogen er reserveret lige nu."
    hasRequest -> "Du har allerede bedt om at låne den."
    else -> null
}
