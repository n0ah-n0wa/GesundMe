package com.n0wa.gesundme.di

import android.app.AlarmManager
import android.content.Context
import com.n0wa.gesundme.core.notification.AlarmWindowScheduler
import com.n0wa.gesundme.core.notification.AndroidAlarmWindowScheduler
import com.n0wa.gesundme.core.notification.AndroidNotificationAvailability
import com.n0wa.gesundme.core.notification.AndroidReminderGateway
import com.n0wa.gesundme.core.notification.AndroidReminderNotifier
import com.n0wa.gesundme.core.notification.DailyReminderScheduler
import com.n0wa.gesundme.core.notification.LastNotifiedLocalDateStore
import com.n0wa.gesundme.core.notification.NotificationAvailability
import com.n0wa.gesundme.core.notification.ReminderDeliveryHandler
import com.n0wa.gesundme.core.notification.ReminderGateway
import com.n0wa.gesundme.core.notification.ReminderNotifier
import com.n0wa.gesundme.core.notification.ReminderReconciler
import com.n0wa.gesundme.core.notification.ReminderScheduler
import com.n0wa.gesundme.core.notification.SharedPreferencesLastNotifiedLocalDateStore
import com.n0wa.gesundme.core.time.ClockProvider
import com.n0wa.gesundme.data.datastore.UserPreferencesDataStore
import com.n0wa.gesundme.data.repository.SettingsRepositoryImpl
import com.n0wa.gesundme.data.repository.WeightRepositoryImpl
import com.n0wa.gesundme.domain.repository.SettingsRepository
import com.n0wa.gesundme.domain.repository.WeightRepository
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
    abstract fun bindWeightRepository(weightRepositoryImpl: WeightRepositoryImpl): WeightRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(settingsRepositoryImpl: SettingsRepositoryImpl): SettingsRepository

    companion object {
        @Provides
        @Singleton
        fun provideUserPreferencesDataStore(@ApplicationContext context: Context): UserPreferencesDataStore =
            UserPreferencesDataStore(context)

        @Provides
        @Singleton
        fun provideAlarmWindowScheduler(@ApplicationContext context: Context): AlarmWindowScheduler {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            return AndroidAlarmWindowScheduler(alarmManager)
        }

        @Provides
        @Singleton
        fun provideReminderScheduler(
            @ApplicationContext context: Context,
            clock: ClockProvider,
            alarmScheduler: AlarmWindowScheduler,
        ): ReminderScheduler = ReminderScheduler(context, clock, alarmScheduler)

        @Provides
        @Singleton
        fun provideReminderGateway(@ApplicationContext context: Context, reminderScheduler: ReminderScheduler): ReminderGateway =
            AndroidReminderGateway(context, reminderScheduler)

        @Provides
        @Singleton
        fun provideDailyReminderScheduler(reminderScheduler: ReminderScheduler): DailyReminderScheduler = reminderScheduler

        @Provides
        @Singleton
        fun provideReminderNotifier(@ApplicationContext context: Context): ReminderNotifier = AndroidReminderNotifier(context)

        @Provides
        @Singleton
        fun provideNotificationAvailability(@ApplicationContext context: Context): NotificationAvailability =
            AndroidNotificationAvailability(context)

        @Provides
        @Singleton
        fun provideLastNotifiedLocalDateStore(@ApplicationContext context: Context): LastNotifiedLocalDateStore =
            SharedPreferencesLastNotifiedLocalDateStore(context)

        @Provides
        @Singleton
        fun provideReminderDeliveryHandler(
            settingsRepository: SettingsRepository,
            weightRepository: WeightRepository,
            clock: ClockProvider,
            notificationAvailability: NotificationAvailability,
            notifier: ReminderNotifier,
            lastNotifiedStore: LastNotifiedLocalDateStore,
            scheduler: DailyReminderScheduler,
        ): ReminderDeliveryHandler = ReminderDeliveryHandler(
            settingsRepository = settingsRepository,
            weightRepository = weightRepository,
            clock = clock,
            notificationAvailability = notificationAvailability,
            notifier = notifier,
            lastNotifiedStore = lastNotifiedStore,
            scheduler = scheduler,
        )

        @Provides
        @Singleton
        fun provideReminderReconciler(settingsRepository: SettingsRepository, reminderGateway: ReminderGateway): ReminderReconciler =
            ReminderReconciler(settingsRepository, reminderGateway)
    }
}
