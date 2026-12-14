package com.alhaq.amniquest.di

import com.alhaq.amniquest.core.utils.FdroidGeminiNanoValidatorProvider
import com.alhaq.amniquest.core.utils.GeminiNanoValidator
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AiModule {
    @Binds
    @Singleton
    abstract fun bindGeminiNanoValidator(impl: FdroidGeminiNanoValidatorProvider): GeminiNanoValidator
}
