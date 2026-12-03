package dk.au.emilieweiss.mylittlelibrary.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

interface GoogleBooksApi {
    /** [query] er f.eks. "isbn:9788702173253". Et ukendt ISBN giver et svar uden "items". */
    @GET("books/v1/volumes")
    suspend fun searchVolumes(
        @Query("q") query: String,
        @Query("key") apiKey: String
    ): GoogleBooksResponse
}

data class GoogleBooksResponse(
    val items: List<GoogleBooksItem>? = null
)

data class GoogleBooksItem(
    val volumeInfo: GoogleBooksVolumeInfo? = null
)

data class GoogleBooksVolumeInfo(
    val title: String? = null,
    val subtitle: String? = null,
    val authors: List<String>? = null,
    val publisher: String? = null,
    val publishedDate: String? = null,
    val description: String? = null,
    val pageCount: Int? = null,
    val imageLinks: GoogleBooksImageLinks? = null
)

data class GoogleBooksImageLinks(
    val thumbnail: String? = null
)
