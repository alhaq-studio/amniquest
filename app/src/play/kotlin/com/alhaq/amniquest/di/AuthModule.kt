package com.alhaq.amniquest.di

import com.alhaq.amniquest.auth.GoogleAuthProvider
import com.alhaq.amniquest.auth.PlayGoogleAuthProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    @Singleton
    abstract fun bindGoogleAuthProvider(impl: PlayGoogleAuthProvider): GoogleAuthProvider
}
