package com.auratv.premium.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.auratv.premium.data.model.ChannelEntity
import com.auratv.premium.data.model.FavoriteEntity
import com.auratv.premium.data.model.ContinueWatchingEntity

@Database(entities = [ChannelEntity::class, FavoriteEntity::class, ContinueWatchingEntity::class], version = 1, exportSchema = false)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun auraDao(): AuraDao
}
