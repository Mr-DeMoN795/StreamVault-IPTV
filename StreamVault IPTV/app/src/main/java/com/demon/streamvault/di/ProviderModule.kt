package com.demon.streamvault.di

import com.demon.streamvault.data.provider.M3uProvider
import com.demon.streamvault.data.provider.Provider
import com.demon.streamvault.data.provider.XtreamCodesProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet

@Module
@InstallIn(SingletonComponent::class)
abstract class ProviderModule {
    @Binds
    @IntoSet
    abstract fun bindXtreamProvider(provider: XtreamCodesProvider): Provider

    @Binds
    @IntoSet
    abstract fun bindM3uProvider(provider: M3uProvider): Provider
}
