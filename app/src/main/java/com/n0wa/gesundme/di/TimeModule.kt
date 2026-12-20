package com.n0wa.gesundme.di

import com.n0wa.gesundme.domain.time.ClockProvider
import com.n0wa.gesundme.domain.time.SystemClockProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {

    @Provides
    @Singleton
    fun provideClockProvider(): ClockProvider {
        return SystemClockProvider()
    }
}
