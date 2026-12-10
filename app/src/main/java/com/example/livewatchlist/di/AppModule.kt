package com.example.livewatchlist.di

import com.example.livewatchlist.data.remote.BinanceMessageParser
import com.example.livewatchlist.data.remote.ExponentialBackoff
import com.example.livewatchlist.data.remote.OkHttpWebSocketDataSource
import com.example.livewatchlist.data.remote.WebSocketDataSource
import com.example.livewatchlist.data.repository.BinanceMarketDataRepository
import com.example.livewatchlist.domain.repository.MarketDataRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Provides
    fun provideBackoff(): ExponentialBackoff = ExponentialBackoff()

    @Provides
    @DefaultDispatcher
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Singleton
    fun provideMarketDataRepository(
        dataSource: WebSocketDataSource,
        parser: BinanceMessageParser,
        backoff: ExponentialBackoff,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): MarketDataRepository = BinanceMarketDataRepository(
        dataSource = dataSource,
        parser = parser,
        backoff = backoff,
        dispatcher = dispatcher,
    )
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataSourceModule {
    @Binds
    abstract fun bindWebSocketDataSource(impl: OkHttpWebSocketDataSource): WebSocketDataSource
}
