package com.alhaq.amniquest.di

import com.alhaq.amniquest.billing.EntitlementRemoteGateway
import com.alhaq.amniquest.billing.SupabaseEntitlementRemoteGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class EntitlementModule {
    @Binds
    @Singleton
    abstract fun bindEntitlementRemoteGateway(
        impl: SupabaseEntitlementRemoteGateway
    ): EntitlementRemoteGateway
}
