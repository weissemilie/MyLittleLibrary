package dk.au.emilieweiss.mylittlelibrary.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {
    private const val BASE_URL = "https://openlibrary.org/"
    private const val GOOGLE_BOOKS_BASE_URL = "https://www.googleapis.com/"
    private const val USER_AGENT = "MyLittleLibrary/1.0 (studieprojekt)"

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build()
                )
            }
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private val googleBooksRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(GOOGLE_BOOKS_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val openLibraryApi: OpenLibraryApi by lazy { retrofit.create(OpenLibraryApi::class.java) }
    val googleBooksApi: GoogleBooksApi by lazy { googleBooksRetrofit.create(GoogleBooksApi::class.java) }
}
