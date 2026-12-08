package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MarketplaceDao {

    // User profile
    @Query("SELECT * FROM user_profiles WHERE id = 'local_primary' LIMIT 1")
    fun observeUserProfile(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProfile(profile: UserProfileEntity)

    // Listings
    @Query("SELECT * FROM listings ORDER BY isFeatured DESC, createdAt DESC")
    fun observeAllListings(): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE isActive = 1 ORDER BY isFeatured DESC, createdAt DESC")
    fun observeActiveListings(): Flow<List<ListingEntity>>

    @Query("SELECT * FROM listings WHERE id = :id LIMIT 1")
    fun observeListingById(id: Long): Flow<ListingEntity?>

    @Query("SELECT * FROM listings WHERE id = :id LIMIT 1")
    suspend fun getListingById(id: Long): ListingEntity?

    @Query("SELECT * FROM listings WHERE cloudId = :cloudId LIMIT 1")
    suspend fun getListingByCloudId(cloudId: String): ListingEntity?

    @Query("SELECT COUNT(*) FROM listings")
    suspend fun countAllListings(): Int

    @Query("SELECT * FROM listings WHERE isActive = 1")
    suspend fun getActiveListingsSnapshot(): List<ListingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListing(listing: ListingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertListings(listings: List<ListingEntity>)

    @Update
    suspend fun updateListing(listing: ListingEntity)

    @Query("DELETE FROM listings WHERE id = :id")
    suspend fun deleteListing(id: Long)

    @Query("DELETE FROM listings WHERE isDevSample = 1")
    suspend fun clearDevSampleListings()

    @Query("DELETE FROM bookings_orders WHERE isDevSample = 1")
    suspend fun clearDevSampleBookings()

    @Query("UPDATE listings SET stockQty = stockQty - :qty WHERE id = :listingId AND stockQty >= :qty")
    suspend fun decrementStock(listingId: Long, qty: Int): Int

    // Bookings & Orders with transactional conflict prevention
    @Query("SELECT * FROM bookings_orders ORDER BY createdAt DESC")
    fun observeAllBookings(): Flow<List<BookingOrderEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM bookings_orders
        WHERE listingId = :listingId
          AND bookingStatus NOT IN ('CANCELLED', 'REJECTED', 'COMPLETED')
          AND startDateEpochDay <= :endDay
          AND endDateEpochDay >= :startDay
          AND (
            startDateEpochDay != endDateEpochDay
            OR (:startHour < (startHour + durationHours) AND (:startHour + :durationHours) > startHour)
          )
        """
    )
    suspend fun countConflictingBookings(
        listingId: Long,
        startDay: Long,
        endDay: Long,
        startHour: Int,
        durationHours: Int
    ): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBookingRaw(booking: BookingOrderEntity): Long

    @Transaction
    suspend fun insertBookingIfAvailable(booking: BookingOrderEntity, checkOverlap: Boolean, decrementProductStock: Boolean): Long {
        if (checkOverlap) {
            val conflicts = countConflictingBookings(
                listingId = booking.listingId,
                startDay = booking.startDateEpochDay,
                endDay = booking.endDateEpochDay,
                startHour = booking.startHour,
                durationHours = booking.durationHours
            )
            if (conflicts > 0) {
                throw IllegalStateException("Selected slot overlaps with an existing active booking. Please pick another date or time.")
            }
        }
        if (decrementProductStock) {
            val updatedRows = decrementStock(booking.listingId, booking.quantity)
            if (updatedRows == 0) {
                throw IllegalStateException("Insufficient stock available for this quantity.")
            }
        }
        return insertBookingRaw(booking)
    }

    @Query("SELECT * FROM bookings_orders WHERE id = :id LIMIT 1")
    suspend fun getBookingById(id: Long): BookingOrderEntity?

    @Query("SELECT * FROM bookings_orders WHERE cloudId = :cloudId LIMIT 1")
    suspend fun getBookingByCloudId(cloudId: String): BookingOrderEntity?

    @Update
    suspend fun updateBooking(booking: BookingOrderEntity)

    // Cart & Wishlist
    @Query("SELECT * FROM cart_items ORDER BY addedAt DESC")
    fun observeCartItems(): Flow<List<CartItemEntity>>

    @Query("SELECT * FROM cart_items WHERE listingId = :listingId LIMIT 1")
    suspend fun getCartItemByListing(listingId: Long): CartItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCartItem(item: CartItemEntity)

    @Query("DELETE FROM cart_items WHERE listingId = :listingId")
    suspend fun removeFromCart(listingId: Long)

    @Query("DELETE FROM cart_items")
    suspend fun clearCart()

    @Query("SELECT * FROM wishlist_items")
    fun observeWishlist(): Flow<List<WishlistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToWishlist(item: WishlistEntity)

    @Query("DELETE FROM wishlist_items WHERE listingId = :listingId")
    suspend fun removeFromWishlist(listingId: Long)

    // Chat
    @Query("SELECT * FROM chat_messages WHERE threadKey = :threadKey ORDER BY createdAt ASC")
    fun observeChatThread(threadKey: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY createdAt DESC")
    fun observeAllChats(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(msg: ChatMessageEntity)

    @Query("UPDATE chat_messages SET isReported = 1 WHERE id = :id")
    suspend fun reportChatMessage(id: Long)

    // Reviews
    @Query("SELECT * FROM reviews WHERE listingId = :listingId ORDER BY createdAt DESC")
    fun observeReviewsForListing(listingId: Long): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews ORDER BY createdAt DESC")
    fun observeAllReviews(): Flow<List<ReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: ReviewEntity)

    @Query("UPDATE reviews SET providerReply = :reply WHERE id = :reviewId")
    suspend fun replyToReview(reviewId: Long, reply: String)

    // Commissions
    @Query("SELECT * FROM commission_rules ORDER BY moduleName ASC")
    fun observeCommissionRules(): Flow<List<CommissionRuleEntity>>

    @Query("SELECT * FROM commission_rules WHERE moduleId = :moduleId LIMIT 1")
    suspend fun getCommissionRule(moduleId: String): CommissionRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommissionRule(rule: CommissionRuleEntity)

    // Disputes & Support
    @Query("SELECT * FROM disputes_tickets ORDER BY createdAt DESC")
    fun observeDisputes(): Flow<List<DisputeTicketEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDispute(ticket: DisputeTicketEntity)

    @Query("UPDATE disputes_tickets SET status = :status, resolutionNote = :note WHERE id = :id")
    suspend fun updateDisputeStatus(id: Long, status: String, note: String)

    // Admin Audit Logs
    @Query("SELECT * FROM admin_audit_logs ORDER BY createdAt DESC LIMIT 100")
    fun observeAuditLogs(): Flow<List<AdminAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AdminAuditLogEntity)
}
