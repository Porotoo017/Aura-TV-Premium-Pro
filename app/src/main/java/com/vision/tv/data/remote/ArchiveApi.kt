package com.vision.tv.data.remote

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ArchiveApi {

    @GET("advancedsearch.php")
    suspend fun searchMovies(
        @Query("q") query: String = DEFAULT_MOVIES_QUERY,
        @Query("fl[]") fields: List<String> = DEFAULT_FIELDS,
        @Query("output") output: String = "json",
        @Query("rows") rows: Int = 50,
        @Query("page") page: Int = 1,
        @Query("sort[]") sort: List<String> = DEFAULT_SORT
    ): ArchiveSearchResponse

    @GET("metadata/{identifier}")
    suspend fun getMetadata(
        @Path("identifier") id: String
    ): ArchiveMetadataResponse

    companion object {
        const val BASE_URL = "https://archive.org/"

        const val DEFAULT_MOVIES_QUERY =
            "mediatype:movies AND collection:feature_films AND (language:Spanish OR language:English)"

        const val DEFAULT_SERIES_QUERY =
            "mediatype:movies AND (collection:classic_tv OR collection:television) AND (language:Spanish OR language:English)"

        val DEFAULT_FIELDS = listOf(
            "identifier",
            "title",
            "year",
            "description",
            "creator"
        )

        val DEFAULT_SORT = listOf("downloads desc")
    }
}
