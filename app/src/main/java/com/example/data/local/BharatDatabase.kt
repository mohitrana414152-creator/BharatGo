package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.BuildConfig
import com.example.core.catalog.MarketplaceModule
import com.example.data.repository.MarketplaceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserProfileEntity::class,
        ListingEntity::class,
        BookingOrderEntity::class,
        CartItemEntity::class,
        WishlistEntity::class,
        ChatMessageEntity::class,
        ReviewEntity::class,
        CommissionRuleEntity::class,
        DisputeTicketEntity::class,
        AdminAuditLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BharatDatabase : RoomDatabase() {
    abstract fun marketplaceDao(): MarketplaceDao

    companion object {
        @Volatile
        private var INSTANCE: BharatDatabase? = null

        fun getInstance(context: Context): BharatDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BharatDatabase::class.java,
                    "bharat_setu_marketplace.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { db ->
                        INSTANCE = db
                        seedConfigDefaultsIfNeeded(db)
                    }
            }
        }

        private fun seedConfigDefaultsIfNeeded(db: BharatDatabase) {
            CoroutineScope(Dispatchers.IO).launch {
                val dao = db.marketplaceDao()
                dao.upsertUserProfile(UserProfileEntity(displayName = "स्थानीय उपयोगकर्ता"))
                MarketplaceModule.entries.forEach { module ->
                    if (dao.getCommissionRule(module.id) == null) {
                        dao.upsertCommissionRule(
                            CommissionRuleEntity(
                                moduleId = module.id,
                                moduleName = module.titleHi,
                                commissionPct = module.defaultCommissionPct,
                                fixedFeeInr = if (module == MarketplaceModule.DELIVERY_LOGISTICS) 15.0 else 0.0,
                                gstPct = 18.0,
                                codAllowed = module.codAllowedByDefault
                            )
                        )
                    }
                }
                // In Debug/Development preview builds only, populate clearly labeled DEV_SAMPLE listings
                // so the user can test browsing, scroll animations, and booking flows immediately.
                if (BuildConfig.DEBUG && dao.countAllListings() == 0) {
                    MarketplaceRepository(dao).seedDevelopmentSampleData()
                }
            }
        }
    }
}
