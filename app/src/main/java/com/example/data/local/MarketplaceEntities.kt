package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: String = "local_primary",
    val displayName: String = "Guest Member",
    val activeRoleIdsCsv: String = "customer",
    val preferredCity: String = "Bilaspur",
    val preferredState: String = "Chhattisgarh",
    val preferredPinCode: String = "495001",
    val addressLine: String = "",
    val kycReferenceNote: String = "Pending KYC Verification",
    val bankAccountMasked: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "listings")
data class ListingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cloudId: String = "",
    val ownerUid: String = "",
    val moduleId: String,
    val subcategory: String,
    val title: String,
    val description: String,
    val ownerName: String,
    val ownerRole: String,
    val priceInr: Double,
    val billingUnit: String,
    val depositInr: Double = 0.0,
    val transportFeeInr: Double = 0.0,
    val conditionLabel: String = "Service / Standard",
    val brand: String = "",
    val stockQty: Int = 1,
    val imageUri: String = "",
    val stateOrUt: String,
    val district: String,
    val tehsil: String = "",
    val cityOrVillage: String,
    val pinCode: String,
    val latitude: Double,
    val longitude: Double,
    val serviceRadiusKm: Int = 25,
    val codEligible: Boolean = false,
    val bookingMode: String = "REQUEST_TO_BOOK",
    val workingHours: String = "08:00 AM - 08:00 PM",
    val experienceYears: Int = 0,
    val certificateOrLicence: String = "",
    val verificationStatus: String = "UNVERIFIED",
    val operatorIncluded: Boolean = false,
    val fuelPolicy: String = "",
    val mileageRules: String = "",
    val warrantyInfo: String = "",
    val returnPolicy: String = "7-day return where applicable",
    val amenitiesCsv: String = "",
    val cancellationPolicy: String = "Free cancellation up to 12 hours before start",
    val isActive: Boolean = true,
    val isFeatured: Boolean = false,
    val isDevSample: Boolean = false,
    val rateNegotiable: Boolean = true,
    val minChargeInr: Double = 0.0,
    val customRateNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookings_orders")
data class BookingOrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cloudId: String = "",
    val ownerUid: String = "",
    val listingId: Long,
    val moduleId: String,
    val listingTitle: String,
    val subcategory: String,
    val customerName: String,
    val providerName: String,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long,
    val startHour: Int,
    val durationHours: Int,
    val durationLabel: String,
    val quantity: Int = 1,
    val baseAmount: Double,
    val additionalCharges: Double,
    val depositAmount: Double,
    val gstAmount: Double,
    val commissionAmount: Double,
    val discountAmount: Double,
    val totalPayable: Double,
    val netProviderPayout: Double,
    val paymentMethod: String,
    val paymentStatus: String,
    val bookingStatus: String,
    val deliveryOtp: String,
    val otpVerified: Boolean = false,
    val pickupAddress: String = "",
    val dropAddress: String = "",
    val packageWeightKg: Double = 0.0,
    val deliveryNotes: String = "",
    val couponCode: String = "",
    val isDevSample: Boolean = false,
    val proposedRateInr: Double = 0.0,
    val ownerCounterRateInr: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listingId: Long,
    val quantity: Int = 1,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "wishlist_items")
data class WishlistEntity(
    @PrimaryKey val listingId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadKey: String,
    val listingId: Long,
    val senderName: String,
    val senderRole: String,
    val messageText: String,
    val isMaskedContactNotice: Boolean = false,
    val isReported: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listingId: Long,
    val bookingId: Long,
    val reviewerName: String,
    val rating: Int,
    val comment: String,
    val providerReply: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "commission_rules")
data class CommissionRuleEntity(
    @PrimaryKey val moduleId: String,
    val moduleName: String,
    val commissionPct: Double,
    val fixedFeeInr: Double,
    val gstPct: Double = 18.0,
    val codAllowed: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "disputes_tickets")
data class DisputeTicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val referenceId: Long,
    val ticketType: String,
    val subject: String,
    val details: String,
    val status: String = "OPEN",
    val resolutionNote: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "admin_audit_logs")
data class AdminAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actionTitle: String,
    val targetEntity: String,
    val detail: String,
    val createdAt: Long = System.currentTimeMillis()
)
