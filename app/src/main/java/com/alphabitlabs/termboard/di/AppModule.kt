package com.alphabitlabs.termboard.di

import android.content.Context
import androidx.room.Room
import com.alphabitlabs.termboard.data.db.AppDatabase
import com.alphabitlabs.termboard.data.db.SnippetDao
import com.alphabitlabs.termboard.data.preferences.KeyboardPreferences
import com.alphabitlabs.termboard.data.repository.SettingsRepository
import com.alphabitlabs.termboard.data.repository.SnippetRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun providePreferences(@ApplicationContext ctx: Context) = KeyboardPreferences(ctx)

    @Provides @Singleton
    fun provideSettingsRepository(prefs: KeyboardPreferences) = SettingsRepository(prefs)

    @Provides @Singleton
    fun provideDatabase(@ApplicationContext ctx: Context): AppDatabase =
        Room.databaseBuilder(ctx, AppDatabase::class.java, "termboard.db").build()

    @Provides @Singleton
    fun provideSnippetDao(db: AppDatabase): SnippetDao = db.snippetDao()

    @Provides @Singleton
    fun provideSnippetRepository(dao: SnippetDao) = SnippetRepository(dao)
}

/** Entry point for the IME service (services can't be @AndroidEntryPoint easily). */
@dagger.hilt.EntryPoint
@InstallIn(SingletonComponent::class)
interface ImeEntryPoint {
    fun settingsRepository(): SettingsRepository
    fun snippetRepository(): SnippetRepository
}
