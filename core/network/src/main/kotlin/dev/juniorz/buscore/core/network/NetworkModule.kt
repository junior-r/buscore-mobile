package dev.juniorz.buscore.core.network

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

private val PLAIN = named("plain")

/**
 * Koin module for HTTP. [baseUrl] comes from BuildConfig (release: the BusCore host only). The
 * authenticated client adds the bearer and refreshes on 401; the plain one is for auth calls and
 * signed APK links (which carry their own authorization).
 */
fun networkModule(
    baseUrl: String,
    onSessionExpired: SessionExpiredListener,
) = module {
    single { Json { ignoreUnknownKeys = true } }
    single(PLAIN) {
        OkHttpClient
            .Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
    single(PLAIN) { retrofit(baseUrl, get(PLAIN), get()) }
    single {
        get<OkHttpClient>(PLAIN)
            .newBuilder()
            .addInterceptor(BearerInterceptor(get()))
            .authenticator(TokenAuthenticator(get(), { get<Retrofit>(PLAIN).create(AuthApi::class.java) }, onSessionExpired))
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }
    single { retrofit(baseUrl, get(), get()) }
    single<AuthApi> { get<Retrofit>(PLAIN).create(AuthApi::class.java) }
    single<SystemApi> { get<Retrofit>().create(SystemApi::class.java) }
    single<CatalogApi> { get<Retrofit>().create(CatalogApi::class.java) }
    single<SessionsApi> { get<Retrofit>().create(SessionsApi::class.java) }
    single<VisualsApi> { get<Retrofit>().create(VisualsApi::class.java) }
    single<AudioJobsApi> { get<Retrofit>().create(AudioJobsApi::class.java) }
    single<KnowledgeApi> { get<Retrofit>().create(KnowledgeApi::class.java) }
    single<StudyApi> { get<Retrofit>().create(StudyApi::class.java) }
    // Voice ask = speech recognition + grounded answer + TTS on the server: allow more than 60 s.
    single<QaApi> {
        val client = get<OkHttpClient>().newBuilder().readTimeout(120, TimeUnit.SECONDS).build()
        retrofit(baseUrl, client, get()).create(QaApi::class.java)
    }
    single<ApkApi> { get<Retrofit>().create(ApkApi::class.java) }
    // Photo analysis may take minutes (detailed analysis on the CLI): own read timeout.
    single<PhotosApi> {
        val client = get<OkHttpClient>().newBuilder().readTimeout(200, TimeUnit.SECONDS).build()
        retrofit(baseUrl, client, get()).create(PhotosApi::class.java)
    }
    // Same origin as the API: Cloudflare (prod) / the web dev server (debug) routes /files/ to tusd.
    single { TusClient(get(), baseUrl.trimEnd('/') + "/files/") }
    single { ApkDownloader(get(PLAIN), baseUrl) }
}

private fun retrofit(
    baseUrl: String,
    client: OkHttpClient,
    json: Json,
): Retrofit =
    Retrofit
        .Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
