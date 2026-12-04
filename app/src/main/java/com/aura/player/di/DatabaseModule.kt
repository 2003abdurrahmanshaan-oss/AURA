package com.aura.player.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.aura.player.data.db.AuraDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AuraDatabase =
        Room.databaseBuilder(context, AuraDatabase::class.java, "aura.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

    /** v2 -> v3: adds metadata and artwork overrides. Existing data is untouched. */
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `metadata_overrides` (`songId` INTEGER NOT NULL, `title` TEXT NOT NULL, " +
                    "`artist` TEXT NOT NULL, `album` TEXT NOT NULL, PRIMARY KEY(`songId`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `artwork_overrides` (`albumId` INTEGER NOT NULL, `path` TEXT NOT NULL, PRIMARY KEY(`albumId`))",
            )
        }
    }

    /** v1 -> v2: adds the lyrics table. Existing playlists, favorites and history are untouched. */
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `lyrics` (`songId` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
                    "`offsetMs` INTEGER NOT NULL, PRIMARY KEY(`songId`))",
            )
        }
    }
}
