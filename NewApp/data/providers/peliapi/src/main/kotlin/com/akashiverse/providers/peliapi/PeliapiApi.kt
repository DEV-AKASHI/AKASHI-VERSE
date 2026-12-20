package com.akashiverse.providers.peliapi

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Rutas mapeadas de peliapi. Todas devuelven URLs directas, nunca HTML reproducible. */
interface PeliapiApi {
    @GET("api/v1/content/latest-episodes")
    suspend fun latestEpisodes(): ApiEnvelope<CatalogDto>

    @GET("api/v1/content/uhd-4k")
    suspend fun uhd4k(@Query("q") query: String? = null): ApiEnvelope<CatalogDto>

    @GET("api/v1/content/catalog")
    suspend fun catalog(
        @Query("type") type: String,
        @Query("genre") genre: String? = null,
        @Query("page") page: Int = 1,
        @Query("year") year: Int? = null,
        @Query("sort") sort: String? = null,
    ): ApiEnvelope<CatalogDto>

    @GET("api/v1/content/recent")
    suspend fun recent(
        @Query("type") type: String,
        @Query("page") page: Int = 1,
    ): ApiEnvelope<CatalogDto>

    @GET("api/v1/content/search")
    suspend fun search(
        @Query("q") query: String,
        @Query("page") page: Int = 1,
    ): ApiEnvelope<List<MediaItemDto>>

    @GET("api/v1/content/info/{slug}")
    suspend fun info(
        @Path("slug", encoded = true) slug: String,
        @Query("type") type: String,
        @Query("provider") provider: String? = null,
    ): ApiEnvelope<InfoDto>

    @GET("api/v1/content/servers")
    suspend fun servers(
        @Query("slug") slug: String,
        @Query("season") season: Int,
        @Query("episode") episode: Int,
        @Query("title") title: String? = null,
        @Query("provider") provider: String? = null,
    ): ApiEnvelope<ServersDto>

    @GET("api/v1/content/resolve")
    suspend fun resolve(
        @Query("url") embedUrl: String,
        @Query("parentUrl") parentUrl: String? = null,
    ): ApiEnvelope<ResolveDto>

    @GET("api/v1/content/preview")
    suspend fun preview(
        @Query("title") title: String,
        @Query("type") type: String = "movie",
        @Query("year") year: Int? = null,
    ): ApiEnvelope<PreviewDto>

    @POST("api/v1/content/preflight")
    suspend fun preflight(@Body request: PreflightRequestDto): ApiEnvelope<PreflightDto>

    @GET("api/v1/tv/channels")
    suspend fun tvChannels(@Query("includeHybrid") includeHybrid: Int = 0): ApiEnvelope<List<PeliapiTvChannelDto>>

    @GET("api/v1/sports/events")
    suspend fun sportsEvents(): ApiEnvelope<List<SportsEventDto>>

    @GET("api/v1/sports/resolve")
    suspend fun resolveSportsStream(@Query("url") url: String): ApiEnvelope<SportsResolvedStreamDto>
}
