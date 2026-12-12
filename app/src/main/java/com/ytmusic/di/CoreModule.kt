package com.ytmusic.di

import android.content.Context
import com.ytmusic.core.airplay.AirPlayManager
import com.ytmusic.core.api.InnertubeApi
import com.ytmusic.core.api.InnertubeConfig
import com.ytmusic.core.api.InnertubeContext
import com.ytmusic.core.cast.CastManager
import com.ytmusic.core.download.DownloadManager
import com.ytmusic.core.equalizer.EqualizerManager
import com.ytmusic.core.karaoke.KaraokeManager
import com.ytmusic.core.lyrics.LyricsParser
import com.ytmusic.core.parser.BrowseParser
import com.ytmusic.core.recognize.RecognizeManager
import com.ytmusic.core.sponsorblock.SponsorBlockManager
import com.ytmusic.core.stream.StreamExtractor
import com.ytmusic.data.repository.YtMusicRepository
import com.ytmusic.player.ExoPlayerProviderImpl
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

@Module
@InstallIn(SingletonComponent::class)
object CoreModule {

    @Provides
    @Singleton
    fun provideInnertubeContext(): InnertubeContext {
        return InnertubeContext()
    }

    @Provides
    @Singleton
    fun provideInnertubeConfig(): InnertubeConfig {
        return InnertubeConfig()
    }

    @Provides
    @Singleton
    fun provideInnertubeApi(
        client: OkHttpClient,
        context: InnertubeContext,
        config: InnertubeConfig
    ): InnertubeApi {
        return InnertubeApi(client, context, config)
    }

    @Provides
    @Singleton
    fun provideStreamExtractor(
        innertubeApi: InnertubeApi,
        context: Context
    ): StreamExtractor {
        return StreamExtractor(innertubeApi, context)
    }

    @Provides
    @Singleton
    fun provideDownloadManager(
        context: Context,
        innertubeApi: InnertubeApi,
        streamExtractor: StreamExtractor,
        client: OkHttpClient
    ): DownloadManager {
        return DownloadManager(context, innertubeApi, streamExtractor, client)
    }

    @Provides
    @Singleton
    fun provideLyricsParser(): LyricsParser {
        return LyricsParser
    }

    @Provides
    @Singleton
    fun provideBrowseParser(): BrowseParser {
        return BrowseParser
    }

    @Provides
    @Singleton
    fun provideSponsorBlockManager(client: OkHttpClient): SponsorBlockManager {
        return SponsorBlockManager(client)
    }

    @Provides
    @Singleton
    fun provideCastManager(context: Context): CastManager {
        return CastManager(context)
    }

    @Provides
    @Singleton
    fun provideAirPlayManager(context: Context): AirPlayManager {
        return AirPlayManager(context)
    }

    @Provides
    @Singleton
    fun provideKaraokeManager(context: Context): KaraokeManager {
        return KaraokeManager(context)
    }

    @Provides
    @Singleton
    fun provideRecognizeManager(context: Context): RecognizeManager {
        return RecognizeManager(context)
    }

    @Provides
    @Singleton
    fun provideRepository(
        innertubeApi: InnertubeApi,
        streamExtractor: StreamExtractor,
        downloadManager: DownloadManager,
        lyricsParser: LyricsParser,
        browseParser: BrowseParser,
        sponsorBlockManager: SponsorBlockManager,
        castManager: CastManager,
        airPlayManager: AirPlayManager,
        karaokeManager: KaraokeManager,
        recognizeManager: RecognizeManager
    ): YtMusicRepository {
        return YtMusicRepository(
            innertubeApi,
            streamExtractor,
            downloadManager,
            lyricsParser,
            browseParser,
            sponsorBlockManager,
            castManager,
            airPlayManager,
            karaokeManager,
            recognizeManager
        )
    }

    @Provides
    @Singleton
    fun provideExoPlayerProvider(
        context: Context,
        streamExtractor: StreamExtractor,
        sponsorBlockManager: SponsorBlockManager
    ): ExoPlayerProviderImpl {
        return ExoPlayerProviderImpl(context, streamExtractor, sponsorBlockManager)
    }

    @Provides
    @Singleton
    fun provideEqualizerManager(
        context: Context,
        exoPlayerProvider: ExoPlayerProviderImpl
    ): EqualizerManager {
        return EqualizerManager(context, exoPlayerProvider)
    }
}