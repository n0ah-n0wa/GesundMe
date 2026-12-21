package com.n0wa.gesundme.di

import com.n0wa.gesundme.core.time.ClockProvider
import com.n0wa.gesundme.core.time.SystemClockProvider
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
    fun provideClockProvider(): ClockProvider = SystemClockProvider()
}
