package com.nuvio.tv.core.di

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.profile.ProfileScopedCredentialStore
import com.nuvio.tv.core.tracking.TrackingProvider
import com.nuvio.tv.core.tracking.TrackingRatingProvider
import com.nuvio.tv.data.mal.AndroidMalAuthStorage
import com.nuvio.tv.data.mal.MalAuthStorage
import com.nuvio.tv.data.mal.MalConfig
import com.nuvio.tv.data.mal.MalHttp
import com.nuvio.tv.data.mal.MalRatings
import com.nuvio.tv.data.mal.MalTrackingProvider
import com.nuvio.tv.data.mal.OkHttpMalHttp
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import javax.inject.Singleton
import okhttp3.OkHttpClient

@Module
@InstallIn(SingletonComponent::class)
abstract class MalModule {
    @Binds
    @Singleton
    abstract fun bindMalAuthStorage(storage: AndroidMalAuthStorage): MalAuthStorage

    @Binds
    @IntoSet
    abstract fun bindMalCredentialStore(storage: AndroidMalAuthStorage): ProfileScopedCredentialStore

    @Binds
    @IntoSet
    abstract fun bindMalTrackingProvider(provider: MalTrackingProvider): TrackingProvider

    @Binds
    @IntoSet
    abstract fun bindMalRatings(provider: MalRatings): TrackingRatingProvider

    companion object {
        @Provides
        @Singleton
        fun provideMalHttp(client: OkHttpClient): MalHttp = OkHttpMalHttp(client)

        @Provides
        @Singleton
        fun provideMalConfig(): MalConfig = MalConfig(BuildConfig.MAL_CLIENT_ID)
    }
}
