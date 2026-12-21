package com.n0wa.gesundme.di

import android.app.AlarmManager
import android.content.Context
import com.n0wa.gesundme.data.datastore.UserPreferencesDataStore
import com.n0wa.gesundme.data.local.dao.WeightEntryDao
import com.n0wa.gesundme.data.repository.SettingsRepositoryImpl
import com.n0wa.gesundme.data.repository.WeightRepositoryImpl
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.domain.repository.WeightRepository
import com.n0wa.gesundme.domain.time.ClockProvider
import com.n0wa.gesundme.presentation.util.AlarmWindowScheduler
import com.n0wa.gesundme.presentation.util.AndroidAlarmWindowScheduler
import com.n0wa.gesundme.presentation.util.AndroidNotificationAvailability
import com.n0wa.gesundme.presentation.util.AndroidReminderGateway
import com.n0wa.gesundme.presentation.util.AndroidReminderNotifier
import com.n0wa.gesundme.presentation.util.DailyReminderScheduler
import com.n0wa.gesundme.presentation.util.LastNotifiedLocalDateStore
import com.n0wa.gesundme.presentation.util.NotificationAvailability
import com.n0wa.gesundme.presentation.util.ReminderDeliveryHandler
import com.n0wa.gesundme.presentation.util.ReminderGateway
import com.n0wa.gesundme.presentation.util.ReminderNotifier
import com.n0wa.gesundme.presentation.util.ReminderReconciler
import com.n0wa.gesundme.presentation.util.ReminderScheduler
import com.n0wa.gesundme.presentation.util.SharedPreferencesLastNotifiedLocalDateStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindWeightRepository(
        weightRepositoryImpl: WeightRepositoryImpl
    ): WeightRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        settingsRepositoryImpl: SettingsRepositoryImpl
    ): SettingsRepository

    companion object {
        @Provides
        @Singleton
        fun provideWeightRepositoryImpl(
            dao: WeightEntryDao
        ): WeightRepositoryImpl {
            return WeightRepositoryImpl(dao)
        }

        @Provides
        @Singleton
        fun provideSettingsRepositoryImpl(
            dataStore: UserPreferencesDataStore
        ): SettingsRepositoryImpl {
            return SettingsRepositoryImpl(dataStore)
        }

        @Provides
        @Singleton
        fun provideUserPreferencesDataStore(
            @ApplicationContext context: Context
        ): UserPreferencesDataStore {
            return UserPreferencesDataStore(context)
        }

        @Provides
        @Singleton
        fun provideAlarmWindowScheduler(
            @ApplicationContext context: Context
        ): AlarmWindowScheduler {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            return AndroidAlarmWindowScheduler(alarmManager)
        }

        @Provides
        @Singleton
        fun provideReminderScheduler(
            @ApplicationContext context: Context,
            clock: ClockProvider,
            alarmScheduler: AlarmWindowScheduler
        ): ReminderScheduler {
            return ReminderScheduler(context, clock, alarmScheduler)
        }

        @Provides
        @Singleton
        fun provideReminderGateway(
            @ApplicationContext context: Context,
            reminderScheduler: ReminderScheduler
        ): ReminderGateway {
            return AndroidReminderGateway(context, reminderScheduler)
        }

        @Provides
        @Singleton
        fun provideDailyReminderScheduler(
            reminderScheduler: ReminderScheduler
        ): DailyReminderScheduler {
            return reminderScheduler
        }

        @Provides
        @Singleton
        fun provideReminderNotifier(
            @ApplicationContext context: Context
        ): ReminderNotifier {
            return AndroidReminderNotifier(context)
        }

        @Provides
        @Singleton
        fun provideNotificationAvailability(
            @ApplicationContext context: Context
        ): NotificationAvailability {
            return AndroidNotificationAvailability(context)
        }

        @Provides
        @Singleton
        fun provideLastNotifiedLocalDateStore(
            @ApplicationContext context: Context
        ): LastNotifiedLocalDateStore {
            return SharedPreferencesLastNotifiedLocalDateStore(context)
        }

        @Provides
        @Singleton
        fun provideReminderDeliveryHandler(
            settingsRepository: SettingsRepository,
            weightRepository: WeightRepository,
            clock: ClockProvider,
            notificationAvailability: NotificationAvailability,
            notifier: ReminderNotifier,
            lastNotifiedStore: LastNotifiedLocalDateStore,
            scheduler: DailyReminderScheduler
        ): ReminderDeliveryHandler {
            return ReminderDeliveryHandler(
                settingsRepository = settingsRepository,
                weightRepository = weightRepository,
                clock = clock,
                notificationAvailability = notificationAvailability,
                notifier = notifier,
                lastNotifiedStore = lastNotifiedStore,
                scheduler = scheduler
            )
        }

        @Provides
        @Singleton
        fun provideReminderReconciler(
            settingsRepository: SettingsRepository,
            reminderGateway: ReminderGateway
        ): ReminderReconciler {
            return ReminderReconciler(settingsRepository, reminderGateway)
        }
    }
}

