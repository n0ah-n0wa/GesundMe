package com.n0wa.gesundme.di

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.n0wa.gesundme.core.time.ClockProvider
import com.n0wa.gesundme.data.backup.BackupAppMetadataDto
import com.n0wa.gesundme.data.backup.BackupDocumentIo
import com.n0wa.gesundme.data.backup.BackupExportCoordinator
import com.n0wa.gesundme.data.backup.BackupExportMapper
import com.n0wa.gesundme.data.backup.BackupExportRepositoryImpl
import com.n0wa.gesundme.data.backup.BackupExportSnapshotSource
import com.n0wa.gesundme.data.backup.BackupImportRepositoryImpl
import com.n0wa.gesundme.data.backup.BackupJsonCodec
import com.n0wa.gesundme.data.backup.BackupPreviewRepositoryImpl
import com.n0wa.gesundme.data.backup.BackupValidator
import com.n0wa.gesundme.data.backup.ContentResolverBackupDocuments
import com.n0wa.gesundme.data.backup.CsvImportRepositoryImpl
import com.n0wa.gesundme.data.backup.CsvPreviewRepositoryImpl
import com.n0wa.gesundme.data.backup.DaoBackupExportSnapshotSource
import com.n0wa.gesundme.domain.backup.CsvPreviewBuilder
import com.n0wa.gesundme.domain.backup.CsvValueParser
import com.n0wa.gesundme.domain.repository.BackupExportRepository
import com.n0wa.gesundme.domain.repository.BackupImportRepository
import com.n0wa.gesundme.domain.repository.BackupPreviewRepository
import com.n0wa.gesundme.domain.repository.CsvImportRepository
import com.n0wa.gesundme.domain.repository.CsvPreviewRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {
    @Binds
    @Singleton
    abstract fun bindSnapshotSource(source: DaoBackupExportSnapshotSource): BackupExportSnapshotSource

    @Binds
    @Singleton
    abstract fun bindBackupExportRepository(repository: BackupExportRepositoryImpl): BackupExportRepository

    @Binds
    @Singleton
    abstract fun bindBackupPreviewRepository(repository: BackupPreviewRepositoryImpl): BackupPreviewRepository

    @Binds
    @Singleton
    abstract fun bindBackupImportRepository(repository: BackupImportRepositoryImpl): BackupImportRepository

    @Binds
    @Singleton
    abstract fun bindCsvPreviewRepository(repository: CsvPreviewRepositoryImpl): CsvPreviewRepository

    @Binds
    @Singleton
    abstract fun bindCsvImportRepository(repository: CsvImportRepositoryImpl): CsvImportRepository

    companion object {
        @Provides
        @Singleton
        fun provideBackupJsonCodec(): BackupJsonCodec = BackupJsonCodec()

        @Provides
        @Singleton
        fun provideBackupExportMapper(): BackupExportMapper = BackupExportMapper()

        @Provides
        @Singleton
        fun provideBackupValidator(clock: ClockProvider): BackupValidator = BackupValidator(nowEpochMillis = clock::epochMillis)

        @Provides
        @Singleton
        fun provideBackupDocumentIo(): BackupDocumentIo = BackupDocumentIo()

        @Provides
        @Singleton
        fun provideCsvPreviewBuilder(clock: ClockProvider): CsvPreviewBuilder = CsvPreviewBuilder(
            valueParser = CsvValueParser(nowEpochMillis = clock::epochMillis, zoneId = clock::zoneId),
        )

        @Provides
        @Singleton
        fun provideBackupDocuments(@ApplicationContext context: Context, io: BackupDocumentIo): ContentResolverBackupDocuments =
            ContentResolverBackupDocuments(context.contentResolver, io)

        @Provides
        @Singleton
        fun provideBackupAppMetadata(@ApplicationContext context: Context): BackupAppMetadataDto {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode
            }
            return BackupAppMetadataDto(
                applicationId = context.packageName,
                versionName = packageInfo.versionName.orEmpty(),
                versionCode = versionCode,
            )
        }

        @Provides
        @Singleton
        fun provideBackupExportCoordinator(
            snapshotSource: BackupExportSnapshotSource,
            codec: BackupJsonCodec,
            mapper: BackupExportMapper,
            documentIo: BackupDocumentIo,
            clock: ClockProvider,
            appMetadata: BackupAppMetadataDto,
        ): BackupExportCoordinator = BackupExportCoordinator(
            snapshotSource = snapshotSource,
            encoder = codec,
            mapper = mapper,
            documentIo = documentIo,
            clock = clock,
            appMetadata = appMetadata,
        )
    }
}
