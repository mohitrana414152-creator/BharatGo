package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.local.BookingOrderEntity
import com.example.data.local.ListingEntity
import com.example.data.local.UserProfileEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val displayName: String = "BharatGo Member",
    val activeRoleIdsCsv: String = "customer",
    val preferredCity: String = "Bilaspur",
    val preferredState: String = "Chhattisgarh",
    val preferredPinCode: String = "495001",
    val addressLine: String = "",
    val kycReferenceNote: String = "",
    val bankAccountMasked: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(): UserProfileEntity = UserProfileEntity(
        id = "local_primary",
        displayName = displayName,
        activeRoleIdsCsv = activeRoleIdsCsv,
        preferredCity = preferredCity,
        preferredState = preferredState,
        preferredPinCode = preferredPinCode,
        addressLine = addressLine,
        kycReferenceNote = kycReferenceNote,
        bankAccountMasked = bankAccountMasked,
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreListing(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val ownerRole: String = "",
    val moduleId: String = "",
    val subcategory: String = "",
    val title: String = "",
    val description: String = "",
    val priceInr: Double = 0.0,
    val billingUnit: String = "",
    val depositInr: Double = 0.0,
    val transportFeeInr: Double = 0.0,
    val stockQty: Int = 1,
    val cityOrVillage: String = "",
    val district: String = "",
    val stateOrUt: String = "",
    val pinCode: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val serviceRadiusKm: Int = 25,
    val codEligible: Boolean = false,
    val bookingMode: String = "REQUEST_TO_BOOK",
    val workingHours: String = "08:00 AM - 08:00 PM",
    val experienceYears: Int = 0,
    val amenitiesCsv: String = "",
    val verificationStatus: String = "SELF_REGISTERED",
    val active: Boolean = true,
    val devSample: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(localId: Long = 0L): ListingEntity = ListingEntity(
        id = localId,
        cloudId = id,
        ownerUid = ownerUid,
        moduleId = moduleId,
        subcategory = subcategory,
        title = title,
        description = description,
        ownerName = ownerName,
        ownerRole = ownerRole,
        priceInr = priceInr,
        billingUnit = billingUnit,
        depositInr = depositInr,
        transportFeeInr = transportFeeInr,
        stockQty = stockQty,
        stateOrUt = stateOrUt,
        district = district,
        cityOrVillage = cityOrVillage,
        pinCode = pinCode,
        latitude = latitude,
        longitude = longitude,
        serviceRadiusKm = serviceRadiusKm,
        codEligible = codEligible,
        bookingMode = bookingMode,
        workingHours = workingHours,
        experienceYears = experienceYears,
        amenitiesCsv = amenitiesCsv,
        verificationStatus = verificationStatus,
        isActive = active,
        isDevSample = devSample,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    companion object {
        fun fromEntityToCreateMap(entity: ListingEntity, ownerUid: String): Map<String, Any> {
            val map = linkedMapOf<String, Any>(
                "ownerUid" to ownerUid,
                "ownerName" to entity.ownerName.ifBlank { "BharatGo Partner" }.take(80),
                "ownerRole" to entity.ownerRole.ifBlank { "Service Provider" }.take(60),
                "moduleId" to entity.moduleId.ifBlank { "human_services" }.take(40),
                "subcategory" to entity.subcategory.ifBlank { "General" }.take(80),
                "title" to entity.title.ifBlank { "BharatGo Listing" }.take(160),
                "description" to entity.description.ifBlank { "Available via BharatGo" }.take(1000),
                "priceInr" to entity.priceInr.coerceIn(1.0, 10_000_000.0),
                "billingUnit" to entity.billingUnit.ifBlank { "per day" }.take(40),
                "depositInr" to entity.depositInr.coerceAtLeast(0.0),
                "transportFeeInr" to entity.transportFeeInr.coerceAtLeast(0.0),
                "stockQty" to entity.stockQty.coerceIn(0, 100_000),
                "cityOrVillage" to entity.cityOrVillage.ifBlank { "Bilaspur" }.take(80),
                "district" to entity.district.ifBlank { "Bilaspur" }.take(80),
                "stateOrUt" to entity.stateOrUt.ifBlank { "Chhattisgarh" }.take(80),
                "pinCode" to entity.pinCode.ifBlank { "495001" }.take(12),
                "latitude" to entity.latitude.coerceIn(-90.0, 90.0),
                "longitude" to entity.longitude.coerceIn(-180.0, 180.0),
                "serviceRadiusKm" to entity.serviceRadiusKm.coerceIn(1, 5000),
                "codEligible" to entity.codEligible,
                "bookingMode" to entity.bookingMode.ifBlank { "REQUEST_TO_BOOK" }.take(40),
                "workingHours" to entity.workingHours.ifBlank { "08:00 AM - 08:00 PM" }.take(80),
                "experienceYears" to entity.experienceYears.coerceIn(0, 80),
                "verificationStatus" to entity.verificationStatus.ifBlank { "SELF_REGISTERED" }.take(40),
                "active" to entity.isActive,
                "devSample" to entity.isDevSample,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (entity.amenitiesCsv.isNotBlank()) {
                map["amenitiesCsv"] = entity.amenitiesCsv.take(300)
            }
            return map
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreBooking(
    @DocumentId val id: String = "",
    val customerUid: String = "",
    val ownerUid: String = "",
    val listingId: String = "",
    val moduleId: String = "",
    val listingTitle: String = "",
    val subcategory: String = "",
    val customerName: String = "",
    val providerName: String = "",
    val startDateEpochDay: Long = 20000L,
    val endDateEpochDay: Long = 20000L,
    val startHour: Int = 9,
    val durationHours: Int = 1,
    val durationLabel: String = "",
    val quantity: Int = 1,
    val totalPayable: Double = 0.0,
    val paymentMethod: String = "COD",
    val paymentStatus: String = "COD_PENDING",
    val bookingStatus: String = "REQUESTED",
    val deliveryOtp: String = "0000",
    val otpVerified: Boolean = false,
    val pickupAddress: String = "",
    val dropAddress: String = "",
    val deliveryNotes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toEntity(localId: Long = 0L, localListingId: Long = 0L): BookingOrderEntity = BookingOrderEntity(
        id = localId,
        cloudId = id,
        ownerUid = ownerUid,
        listingId = localListingId,
        moduleId = moduleId,
        listingTitle = listingTitle,
        subcategory = subcategory,
        customerName = customerName,
        providerName = providerName,
        startDateEpochDay = startDateEpochDay,
        endDateEpochDay = endDateEpochDay,
        startHour = startHour,
        durationHours = durationHours,
        durationLabel = durationLabel,
        quantity = quantity,
        baseAmount = totalPayable,
        additionalCharges = 0.0,
        depositAmount = 0.0,
        gstAmount = 0.0,
        commissionAmount = totalPayable * 0.05,
        discountAmount = 0.0,
        totalPayable = totalPayable,
        netProviderPayout = totalPayable * 0.95,
        paymentMethod = paymentMethod,
        paymentStatus = paymentStatus,
        bookingStatus = bookingStatus,
        deliveryOtp = deliveryOtp,
        otpVerified = otpVerified,
        pickupAddress = pickupAddress,
        dropAddress = dropAddress,
        deliveryNotes = deliveryNotes,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )

    companion object {
        fun fromEntityToCreateMap(
            entity: BookingOrderEntity,
            customerUid: String,
            ownerUid: String,
            cloudListingId: String
        ): Map<String, Any> {
            val safeStatus = if (entity.bookingStatus == "ACCEPTED") "ACCEPTED" else "REQUESTED"
            val map = linkedMapOf<String, Any>(
                "customerUid" to customerUid,
                "ownerUid" to ownerUid.ifBlank { customerUid },
                "listingId" to cloudListingId,
                "moduleId" to entity.moduleId.ifBlank { "human_services" }.take(40),
                "listingTitle" to entity.listingTitle.ifBlank { "BharatGo Booking" }.take(160),
                "subcategory" to entity.subcategory.ifBlank { "General" }.take(80),
                "customerName" to entity.customerName.ifBlank { "Customer" }.take(80),
                "providerName" to entity.providerName.ifBlank { "Partner" }.take(80),
                "startDateEpochDay" to entity.startDateEpochDay.coerceAtLeast(19000L),
                "endDateEpochDay" to entity.endDateEpochDay.coerceAtLeast(entity.startDateEpochDay.coerceAtLeast(19000L)),
                "startHour" to entity.startHour.coerceIn(0, 23),
                "durationHours" to entity.durationHours.coerceIn(1, 720),
                "durationLabel" to entity.durationLabel.ifBlank { "Scheduled" }.take(60),
                "quantity" to entity.quantity.coerceIn(1, 1000),
                "totalPayable" to entity.totalPayable.coerceAtLeast(0.0),
                "paymentMethod" to entity.paymentMethod.ifBlank { "COD" }.take(40),
                "paymentStatus" to entity.paymentStatus.ifBlank { "COD_PENDING" }.take(50),
                "bookingStatus" to safeStatus,
                "deliveryOtp" to entity.deliveryOtp.take(4).padStart(4, '0'),
                "otpVerified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (entity.pickupAddress.isNotBlank()) map["pickupAddress"] = entity.pickupAddress.take(240)
            if (entity.dropAddress.isNotBlank()) map["dropAddress"] = entity.dropAddress.take(240)
            if (entity.deliveryNotes.isNotBlank()) map["deliveryNotes"] = entity.deliveryNotes.take(500)
            return map
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreWishlistItem(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val title: String = "",
    val createdAt: Timestamp? = null
)
