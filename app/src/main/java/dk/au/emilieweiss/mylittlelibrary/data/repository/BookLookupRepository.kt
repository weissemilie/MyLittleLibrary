package dk.au.emilieweiss.mylittlelibrary.data.repository

import android.util.Log
import com.google.gson.JsonParseException
import dk.au.emilieweiss.mylittlelibrary.BuildConfig
import dk.au.emilieweiss.mylittlelibrary.data.model.Book
import dk.au.emilieweiss.mylittlelibrary.data.remote.GoogleBooksApi
import dk.au.emilieweiss.mylittlelibrary.data.remote.OpenLibraryApi
import dk.au.emilieweiss.mylittlelibrary.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class BookLookupException(message: String, cause: Throwable? = null) : Exception(message, cause)

private const val TAG = "BookLookupRepository"

private val sentenceEnd = Regex("""[.!?…]+(?=\s|$)""")

/** Første sætning af en tekst, eller hele teksten hvis der ikke er et sætningsslut. */
private fun firstSentence(text: String): String {
    val clean = text.trim().replace(Regex("\\s+"), " ")
    val end = sentenceEnd.find(clean)?.range?.last
    return (if (end != null) clean.substring(0, end + 1) else clean).take(300)
}

/** Oversætter en exception til en forståelig fejl. Kun rigtige netværksfejl får forbindelsesbeskeden. */
private fun Exception.toLookupException(source: String): BookLookupException = when (this) {
    is SocketTimeoutException ->
        BookLookupException("$source svarer for langsomt. Prøv igen om lidt.", this)
    is UnknownHostException, is ConnectException ->
        BookLookupException("Kunne ikke få forbindelse. Tjek din internetforbindelse.", this)
    is SSLException ->
        BookLookupException("Den sikre forbindelse til $source kunne ikke oprettes.", this)
    is HttpException ->
        BookLookupException("$source svarede med en fejl (${code()}). Prøv igen senere.", this)
    is JsonParseException ->
        BookLookupException("Svaret fra $source kunne ikke læses.", this)
    is IOException ->
        BookLookupException("Der opstod en netværksfejl. Prøv igen.", this)
    else ->
        BookLookupException("Noget uventet gik galt under opslaget.", this)
}

/** Google Books leverer http-links og en "curl"-effekt på siden af forsiden. */
private fun cleanGoogleThumbnail(url: String): String =
    url.trim().replaceFirst("http://", "https://").replace("&edge=curl", "")

/** [hasRealCover] er false når coverUrl kun er et gæt, som måske giver 404. */
private class Found(val book: Book, val hasRealCover: Boolean)

class BookLookupRepository(
    private val api: OpenLibraryApi = RetrofitClient.openLibraryApi,
    private val googleApi: GoogleBooksApi = RetrofitClient.googleBooksApi,
    private val googleApiKey: String = BuildConfig.GOOGLE_BOOKS_API_KEY
) {
    /**
     * Prøver Open Library og derefter Google Books. Returnerer null hvis ingen af dem kender bogen.
     * Kaster [BookLookupException] kun hvis begge kilder fejler.
     */
    suspend fun lookupByIsbn(isbn: String): Book? = withContext(Dispatchers.IO) {
        val cleanIsbn = isbn.filterNot { it.isWhitespace() || it == '-' }
        if (cleanIsbn.isEmpty()) return@withContext null

        var openLibraryError: BookLookupException? = null
        val openLibrary = try {
            fromOpenLibrary(cleanIsbn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Open Library fejlede for ISBN $cleanIsbn: ${e::class.java.name}: ${e.message}", e)
            openLibraryError = e.toLookupException("Open Library")
            null
        }

        // Open Library er fyldestgørende, så Google Books er unødvendig
        if (openLibrary != null && openLibrary.hasRealCover && openLibrary.book.description.isNotBlank()) {
            Log.d(TAG, "ISBN $cleanIsbn fundet via Open Library")
            return@withContext openLibrary.book
        }

        var googleError: BookLookupException? = null
        val google = try {
            fromGoogleBooks(cleanIsbn)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Books fejlede for ISBN $cleanIsbn: ${e::class.java.name}: ${e.message}", e)
            googleError = e.toLookupException("Google Books")
            null
        }

        when {
            openLibrary != null && google != null -> {
                Log.d(TAG, "ISBN $cleanIsbn fundet via Open Library, mangler udfyldt fra Google Books")
                merge(openLibrary, google.book)
            }
            openLibrary != null -> {
                Log.d(TAG, "ISBN $cleanIsbn fundet via Open Library")
                openLibrary.book
            }
            google != null -> {
                Log.d(TAG, "ISBN $cleanIsbn fundet via Google Books")
                google.book
            }
            openLibraryError != null && googleError != null -> throw openLibraryError
            else -> {
                Log.d(TAG, "ISBN $cleanIsbn blev ikke fundet i nogen kilde")
                null
            }
        }
    }

    /** Open Library-bogen, hvor tomme felter udfyldes fra Google Books. */
    private fun merge(primary: Found, fallback: Book): Book {
        val p = primary.book
        return p.copy(
            author = p.author.ifBlank { fallback.author },
            description = p.description.ifBlank { fallback.description },
            publisher = p.publisher.ifBlank { fallback.publisher },
            numberOfPages = p.numberOfPages ?: fallback.numberOfPages,
            coverUrl = if (primary.hasRealCover || fallback.coverUrl.isBlank()) p.coverUrl else fallback.coverUrl
        )
    }

    private suspend fun fromOpenLibrary(cleanIsbn: String): Found? {
        val data = api.getBooksByIsbn("ISBN:$cleanIsbn")["ISBN:$cleanIsbn"] ?: return null
        val title = data.title?.takeIf { it.isNotBlank() } ?: return null
        val realCover = data.cover?.large?.takeIf { it.isNotBlank() }

        return Found(
            Book(
                isbn = cleanIsbn,
                title = title,
                author = data.authors.orEmpty().mapNotNull { it.name?.takeIf(String::isNotBlank) }.joinToString(", "),
                description = data.excerpts.orEmpty()
                    .firstNotNullOfOrNull { it.text?.takeIf(String::isNotBlank) }
                    ?.let(::firstSentence)
                    .orEmpty(),
                publisher = data.publishers.orEmpty()
                    .mapNotNull { it.name?.takeIf(String::isNotBlank) }
                    .joinToString(", "),
                numberOfPages = data.numberOfPages?.takeIf { it > 0 },
                // ?default=false giver 404 i stedet for et tomt billede, så skærmen kan vise sit eget pladsholderkort
                coverUrl = realCover ?: "https://covers.openlibrary.org/b/isbn/$cleanIsbn-L.jpg?default=false"
            ),
            hasRealCover = realCover != null
        )
    }

    private suspend fun fromGoogleBooks(cleanIsbn: String): Found? {
        if (googleApiKey.isBlank()) {
            Log.d(TAG, "GOOGLE_BOOKS_API_KEY mangler, springer Google Books over")
            return null
        }
        val response = try {
            googleApi.searchVolumes("isbn:$cleanIsbn", googleApiKey)
        } catch (e: HttpException) {
            if (e.code() == 429) {
                Log.w(TAG, "Google Books svarede 429 (kvote overskredet) for ISBN $cleanIsbn, behandles som ikke fundet")
                return null
            }
            throw e
        }
        val info = response.items
            ?.firstNotNullOfOrNull { it.volumeInfo?.takeIf { v -> !v.title.isNullOrBlank() } }
            ?: return null
        val cover = info.imageLinks?.thumbnail?.takeIf { it.isNotBlank() }?.let(::cleanGoogleThumbnail)

        return Found(
            Book(
                isbn = cleanIsbn,
                title = info.title.orEmpty().trim().let { title ->
                    val subtitle = info.subtitle?.trim().orEmpty()
                    if (subtitle.isEmpty() || title.contains(subtitle, ignoreCase = true)) title
                    else "$title: $subtitle"
                },
                author = info.authors.orEmpty().filter { it.isNotBlank() }.joinToString(", "),
                description = info.description?.takeIf { it.isNotBlank() }?.let(::firstSentence).orEmpty(),
                publisher = info.publisher.orEmpty().trim(),
                numberOfPages = info.pageCount?.takeIf { it > 0 },
                coverUrl = cover.orEmpty()
            ),
            hasRealCover = cover != null
        )
    }
}
