package com.alhaq.amniquest.di

import com.alhaq.amniquest.feedback.FeedbackRemoteGateway
import com.alhaq.amniquest.feedback.SupabaseFeedbackRemoteGateway
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FeedbackModule {
    @Binds
    @Singleton
    abstract fun bindFeedbackRemoteGateway(
        impl: SupabaseFeedbackRemoteGateway
    ): FeedbackRemoteGateway
}
