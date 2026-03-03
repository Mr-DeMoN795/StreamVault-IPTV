package com.demon.streamvault.data.provider

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProviderRegistry @Inject constructor(
    providers: Set<@JvmSuppressWildcards Provider>
) {
    private val byType = providers.associateBy { it.type }

    fun getProvider(type: String): Provider? = byType[type]
}
