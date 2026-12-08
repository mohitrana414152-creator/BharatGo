package com.example.data.repository

import com.example.core.catalog.MarketplaceCompliance
import com.example.core.catalog.MarketplaceModule
import com.example.core.location.IndiaLocationDirectory
import com.example.data.local.*
import kotlinx.coroutines.flow.Flow
import kotlin.math.max
import kotlin.random.Random

data class PricingBreakdown(
    val baseAmount: Double,
    val additionalCharges: Double,
    val depositAmount: Double,
    val gstAmount: Double,
    val commissionAmount: Double,
    val discountAmount: Double,
    val totalPayable: Double,
    val netProviderPayout: Double,
    val commissionPctUsed: Double
)

class MarketplaceRepository(private val dao: MarketplaceDao) {

    val userProfile: Flow<UserProfileEntity?> = dao.observeUserProfile()
    val allListings: Flow<List<ListingEntity>> = dao.observeAllListings()
    val activeListings: Flow<List<ListingEntity>> = dao.observeActiveListings()
    val allBookings: Flow<List<BookingOrderEntity>> = dao.observeAllBookings()
    val cartItems: Flow<List<CartItemEntity>> = dao.observeCartItems()
    val wishlist: Flow<List<WishlistEntity>> = dao.observeWishlist()
    val allChats: Flow<List<ChatMessageEntity>> = dao.observeAllChats()
    val allReviews: Flow<List<ReviewEntity>> = dao.observeAllReviews()
    val commissionRules: Flow<List<CommissionRuleEntity>> = dao.observeCommissionRules()
    val disputes: Flow<List<DisputeTicketEntity>> = dao.observeDisputes()
    val auditLogs: Flow<List<AdminAuditLogEntity>> = dao.observeAuditLogs()

    fun observeListing(id: Long): Flow<ListingEntity?> = dao.observeListingById(id)
    fun observeChatThread(threadKey: String): Flow<List<ChatMessageEntity>> = dao.observeChatThread(threadKey)
    fun observeReviews(listingId: Long): Flow<List<ReviewEntity>> = dao.observeReviewsForListing(listingId)

    suspend fun updateProfile(profile: UserProfileEntity) {
        dao.upsertUserProfile(profile.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun createListing(listing: ListingEntity): Result<Long> {
        val prohibited = MarketplaceCompliance.containsProhibitedContent("${listing.title} ${listing.description}")
        if (prohibited != null) {
            return Result.failure(IllegalArgumentException("Prohibited item/term detected ('$prohibited'). Listing blocked by marketplace safety policy."))
        }
        if (listing.title.isBlank() || listing.priceInr <= 0) {
            return Result.failure(IllegalArgumentException("Please enter a valid title and positive price in INR."))
        }
        val id = dao.insertListing(listing)
        return Result.success(id)
    }

    suspend fun toggleListingActive(listing: ListingEntity) {
        dao.updateListing(listing.copy(isActive = !listing.isActive))
    }

    suspend fun updateListingPriceAndStock(listing: ListingEntity, newPrice: Double, newStock: Int) {
        dao.updateListing(listing.copy(priceInr = newPrice.coerceAtLeast(1.0), stockQty = newStock.coerceAtLeast(0)))
    }

    suspend fun updateListingOwnerRate(
        listing: ListingEntity,
        newPrice: Double,
        billingUnit: String,
        rateNegotiable: Boolean,
        minChargeInr: Double,
        customRateNote: String,
        latitude: Double = listing.latitude,
        longitude: Double = listing.longitude
    ) {
        val safePrice = newPrice.coerceAtLeast(1.0)
        val safeMin = minChargeInr.coerceIn(0.0, safePrice)
        dao.updateListing(
            listing.copy(
                priceInr = safePrice,
                billingUnit = billingUnit.ifBlank { listing.billingUnit },
                rateNegotiable = rateNegotiable,
                minChargeInr = safeMin,
                customRateNote = customRateNote.trim(),
                latitude = latitude,
                longitude = longitude
            )
        )
    }

    suspend fun verifyListingAsAdmin(listing: ListingEntity, newStatus: String) {
        dao.updateListing(listing.copy(verificationStatus = newStatus))
        dao.insertAuditLog(
            AdminAuditLogEntity(
                actionTitle = "Listing Verification Updated",
                targetEntity = "Listing #${listing.id}",
                detail = "${listing.title} set to $newStatus"
            )
        )
    }

    suspend fun deleteListing(listingId: Long) {
        dao.deleteListing(listingId)
    }

    suspend fun ensureOsmPlaceListing(
        osmPlace: com.example.core.location.OsmLivePlace,
        anchorLocation: com.example.core.location.IndiaLocationNode,
        isHindi: Boolean,
        ownerOverridePriceInr: Double? = null,
        ownerOverrideUnit: String? = null,
        ownerOverrideName: String? = null,
        ownerRateNote: String = "",
        rateNegotiable: Boolean = true,
        minChargeInr: Double = 0.0,
        isClaimedByOwner: Boolean = false
    ): Long {
        val cloudKey = "osm_${osmPlace.osmId}"
        val existing = dao.getListingByCloudId(cloudKey)
        if (existing != null) {
            if (isClaimedByOwner) {
                val safePrice = (ownerOverridePriceInr ?: existing.priceInr).coerceAtLeast(1.0)
                val updated = existing.copy(
                    priceInr = safePrice,
                    billingUnit = ownerOverrideUnit?.takeIf { it.isNotBlank() } ?: existing.billingUnit,
                    ownerName = ownerOverrideName?.takeIf { it.isNotBlank() } ?: existing.ownerName,
                    customRateNote = ownerRateNote.trim(),
                    rateNegotiable = rateNegotiable,
                    minChargeInr = minChargeInr.coerceIn(0.0, safePrice),
                    verificationStatus = "OWNER_VERIFIED",
                    conditionLabel = "OWNER_PRICED_MAP",
                    bookingMode = "INSTANT",
                    isFeatured = true
                )
                dao.updateListing(updated)
            }
            return existing.id
        }
        val entity = osmPlace.toListingEntity(
            anchorLocation = anchorLocation,
            isHindi = isHindi,
            ownerOverridePriceInr = ownerOverridePriceInr,
            ownerOverrideUnit = ownerOverrideUnit,
            ownerOverrideName = ownerOverrideName,
            ownerRateNote = ownerRateNote,
            isClaimedByOwner = isClaimedByOwner
        ).copy(
            rateNegotiable = rateNegotiable,
            minChargeInr = minChargeInr.coerceAtLeast(0.0)
        )
        return dao.insertListing(entity)
    }

    suspend fun updateListingCloudMetadata(localId: Long, cloudId: String, ownerUid: String) {
        val current = dao.getListingById(localId) ?: return
        dao.updateListing(current.copy(cloudId = cloudId, ownerUid = ownerUid))
    }

    suspend fun updateBookingCloudMetadata(localId: Long, cloudId: String, ownerUid: String) {
        val current = dao.getBookingById(localId) ?: return
        dao.updateBooking(current.copy(cloudId = cloudId, ownerUid = ownerUid))
    }

    suspend fun syncCloudListingsToLocal(cloudListings: List<com.example.data.firebase.FirestoreListing>) {
        cloudListings.forEach { remote ->
            if (remote.id.isBlank()) return@forEach
            val existing = dao.getListingByCloudId(remote.id)
            if (existing != null) {
                dao.updateListing(
                    existing.copy(
                        ownerUid = remote.ownerUid,
                        title = remote.title,
                        description = remote.description,
                        priceInr = remote.priceInr,
                        billingUnit = remote.billingUnit,
                        stockQty = remote.stockQty,
                        isActive = remote.active,
                        amenitiesCsv = remote.amenitiesCsv,
                        workingHours = remote.workingHours,
                        latitude = remote.latitude,
                        longitude = remote.longitude,
                        cityOrVillage = remote.cityOrVillage,
                        district = remote.district,
                        stateOrUt = remote.stateOrUt,
                        pinCode = remote.pinCode,
                        verificationStatus = remote.verificationStatus
                    )
                )
            } else {
                dao.insertListing(remote.toEntity(localId = 0L))
            }
        }
    }

    suspend fun syncCloudBookingsToLocal(cloudBookings: List<com.example.data.firebase.FirestoreBooking>) {
        cloudBookings.forEach { remote ->
            if (remote.id.isBlank()) return@forEach
            val existing = dao.getBookingByCloudId(remote.id)
            if (existing != null) {
                dao.updateBooking(
                    existing.copy(
                        bookingStatus = remote.bookingStatus,
                        paymentStatus = remote.paymentStatus,
                        otpVerified = remote.otpVerified,
                        deliveryNotes = remote.deliveryNotes,
                        updatedAt = remote.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
            } else {
                val localListing = dao.getListingByCloudId(remote.listingId)
                dao.insertBookingRaw(
                    remote.toEntity(
                        localId = 0L,
                        localListingId = localListing?.id ?: 0L
                    )
                )
            }
        }
    }

    suspend fun calculatePricing(
        listing: ListingEntity,
        quantityOrUnits: Int,
        couponCode: String,
        customUnitRateInr: Double? = null
    ): PricingBreakdown {
        val rule = dao.getCommissionRule(listing.moduleId)
        val commissionPct = rule?.commissionPct ?: MarketplaceModule.fromId(listing.moduleId).defaultCommissionPct
        val fixedFee = rule?.fixedFeeInr ?: 0.0
        val gstPct = rule?.gstPct ?: 18.0

        val units = quantityOrUnits.coerceAtLeast(1)
        val unitRate = if (customUnitRateInr != null && customUnitRateInr > 0.0) {
            max(customUnitRateInr, listing.minChargeInr.coerceAtLeast(1.0))
        } else {
            listing.priceInr
        }
        val base = unitRate * units
        val additional = listing.transportFeeInr + fixedFee
        val deposit = listing.depositInr
        val commission = (base * (commissionPct / 100.0)) + fixedFee
        val gst = commission * (gstPct / 100.0)
        val discount = if (couponCode.trim().equals("BHARAT50", ignoreCase = true) && base >= 500.0) 50.0 else 0.0
        val total = max(0.0, base + additional + deposit + gst - discount)
        val netPayout = max(0.0, base + listing.transportFeeInr - commission)

        return PricingBreakdown(
            baseAmount = base,
            additionalCharges = additional,
            depositAmount = deposit,
            gstAmount = gst,
            commissionAmount = commission,
            discountAmount = discount,
            totalPayable = total,
            netProviderPayout = netPayout,
            commissionPctUsed = commissionPct
        )
    }

    suspend fun createBookingOrOrder(
        listing: ListingEntity,
        customerName: String,
        startDateEpochDay: Long,
        endDateEpochDay: Long,
        startHour: Int,
        durationHours: Int,
        durationLabel: String,
        quantity: Int,
        paymentMethod: String,
        pickupAddress: String,
        dropAddress: String,
        packageWeightKg: Double,
        deliveryNotes: String,
        couponCode: String,
        proposedRateInr: Double = 0.0
    ): Result<BookingOrderEntity> {
        return try {
            if (paymentMethod in listOf("UPI", "CARD", "NETBANKING", "WALLET")) {
                return Result.failure(
                    IllegalStateException(
                        "Please select Cash on Delivery, Scan UPI QR, or Request-to-Book."
                    )
                )
            }
            if (paymentMethod == "COD" && !listing.codEligible) {
                return Result.failure(IllegalArgumentException("Cash on Delivery is not enabled for this category/listing."))
            }

            val units = if (listing.moduleId == MarketplaceModule.BUY_SELL.id) quantity else durationHours.coerceAtLeast(1)
            val hasCustomOffer = listing.rateNegotiable && proposedRateInr > 0.0 && kotlin.math.abs(proposedRateInr - listing.priceInr) >= 1.0
            val effectiveOfferRate = if (hasCustomOffer) {
                max(proposedRateInr, listing.minChargeInr.coerceAtLeast(1.0))
            } else 0.0

            val pricing = calculatePricing(
                listing = listing,
                quantityOrUnits = units,
                couponCode = couponCode,
                customUnitRateInr = effectiveOfferRate.takeIf { it > 0.0 }
            )
            val otp = Random.nextInt(1000, 9999).toString()
            val isProduct = listing.moduleId == MarketplaceModule.BUY_SELL.id
            val isInstant = listing.bookingMode == "INSTANT" && !hasCustomOffer
            val combinedNotes = if (hasCustomOffer) {
                listOfNotNull(
                    "Customer Offer: ₹${effectiveOfferRate.toInt()}/${listing.billingUnit}",
                    deliveryNotes.takeIf { it.isNotBlank() }
                ).joinToString(" | ")
            } else deliveryNotes

            val booking = BookingOrderEntity(
                listingId = listing.id,
                moduleId = listing.moduleId,
                listingTitle = listing.title,
                subcategory = listing.subcategory,
                customerName = customerName.ifBlank { "Local Customer" },
                providerName = listing.ownerName,
                startDateEpochDay = startDateEpochDay,
                endDateEpochDay = endDateEpochDay.coerceAtLeast(startDateEpochDay),
                startHour = startHour,
                durationHours = durationHours.coerceAtLeast(1),
                durationLabel = durationLabel,
                quantity = quantity.coerceAtLeast(1),
                baseAmount = pricing.baseAmount,
                additionalCharges = pricing.additionalCharges,
                depositAmount = pricing.depositAmount,
                gstAmount = pricing.gstAmount,
                commissionAmount = pricing.commissionAmount,
                discountAmount = pricing.discountAmount,
                totalPayable = pricing.totalPayable,
                netProviderPayout = pricing.netProviderPayout,
                paymentMethod = paymentMethod,
                paymentStatus = when (paymentMethod) {
                    "COD" -> "COD_PENDING"
                    "UPI_QR" -> "UPI_QR_PENDING_VERIFICATION"
                    else -> "PAY_ON_CONFIRMATION"
                },
                bookingStatus = if (isInstant) "ACCEPTED" else "REQUESTED",
                deliveryOtp = otp,
                pickupAddress = pickupAddress,
                dropAddress = dropAddress,
                packageWeightKg = packageWeightKg,
                deliveryNotes = combinedNotes,
                couponCode = couponCode.trim(),
                isDevSample = false,
                proposedRateInr = effectiveOfferRate
            )

            val newId = dao.insertBookingIfAvailable(
                booking = booking,
                checkOverlap = !isProduct,
                decrementProductStock = isProduct
            )
            Result.success(booking.copy(id = newId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendBookingCounterOffer(
        booking: BookingOrderEntity,
        counterRateInr: Double
    ): BookingOrderEntity {
        val safeRate = counterRateInr.coerceAtLeast(1.0)
        val units = if (booking.moduleId == MarketplaceModule.BUY_SELL.id) booking.quantity else booking.durationHours.coerceAtLeast(1)
        val rule = dao.getCommissionRule(booking.moduleId)
        val commissionPct = rule?.commissionPct ?: MarketplaceModule.fromId(booking.moduleId).defaultCommissionPct
        val fixedFee = rule?.fixedFeeInr ?: 0.0
        val gstPct = rule?.gstPct ?: 18.0

        val newBase = safeRate * units
        val newCommission = (newBase * (commissionPct / 100.0)) + fixedFee
        val newGst = newCommission * (gstPct / 100.0)
        val newTotal = max(0.0, newBase + booking.additionalCharges + booking.depositAmount + newGst - booking.discountAmount)
        val newPayout = max(0.0, newBase - newCommission)
        val counterTag = "Owner Counter: ₹${safeRate.toInt()}"
        val updatedNotes = listOf(counterTag, booking.deliveryNotes.takeIf { it.isNotBlank() })
            .filterNotNull()
            .joinToString(" | ")
            .take(500)

        val updated = booking.copy(
            baseAmount = newBase,
            gstAmount = newGst,
            commissionAmount = newCommission,
            totalPayable = newTotal,
            netProviderPayout = newPayout,
            ownerCounterRateInr = safeRate,
            bookingStatus = "REQUESTED",
            deliveryNotes = updatedNotes,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateBooking(updated)
        return updated
    }

    suspend fun updateBookingStatus(booking: BookingOrderEntity, newStatus: String) {
        dao.updateBooking(
            booking.copy(
                bookingStatus = newStatus,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun verifyOtpAndComplete(booking: BookingOrderEntity, enteredOtp: String, proofNote: String): Result<Unit> {
        if (enteredOtp.trim() != booking.deliveryOtp) {
            return Result.failure(IllegalArgumentException("Invalid 4-digit Delivery/Service OTP. Ask the customer for the OTP shown on their booking card."))
        }
        dao.updateBooking(
            booking.copy(
                otpVerified = true,
                bookingStatus = "COMPLETED",
                paymentStatus = if (booking.paymentMethod == "COD") "COD_COLLECTED" else "SETTLED_LOCAL",
                deliveryNotes = proofNote.ifBlank { booking.deliveryNotes },
                updatedAt = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    suspend fun addToCart(listingId: Long) {
        val existing = dao.getCartItemByListing(listingId)
        if (existing != null) {
            dao.upsertCartItem(existing.copy(quantity = existing.quantity + 1))
        } else {
            dao.upsertCartItem(CartItemEntity(listingId = listingId, quantity = 1))
        }
    }

    suspend fun updateCartQty(item: CartItemEntity, delta: Int) {
        val next = item.quantity + delta
        if (next <= 0) dao.removeFromCart(item.listingId)
        else dao.upsertCartItem(item.copy(quantity = next))
    }

    suspend fun clearCart() = dao.clearCart()

    suspend fun toggleWishlist(listingId: Long, currentlySaved: Boolean) {
        if (currentlySaved) dao.removeFromWishlist(listingId)
        else dao.addToWishlist(WishlistEntity(listingId = listingId))
    }

    suspend fun sendChatMessage(listingId: Long, threadKey: String, senderName: String, senderRole: String, rawText: String) {
        val clean = rawText.trim()
        if (clean.isEmpty()) return
        // Mask raw 10-digit Indian phone numbers & emails to protect private contact details
        val phoneRegex = Regex("(?<!\\d)(\\+?91[-\\s]?)?[6-9]\\d{9}(?!\\d)")
        val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val masked = clean
            .replace(phoneRegex, "[Phone Masked for Privacy]")
            .replace(emailRegex, "[Email Masked for Privacy]")
        val hadMasking = masked != clean

        dao.insertChatMessage(
            ChatMessageEntity(
                threadKey = threadKey,
                listingId = listingId,
                senderName = senderName,
                senderRole = senderRole,
                messageText = masked,
                isMaskedContactNotice = hadMasking
            )
        )
    }

    suspend fun reportChatMessage(messageId: Long) {
        dao.reportChatMessage(messageId)
    }

    suspend fun submitReview(listingId: Long, bookingId: Long, reviewerName: String, rating: Int, comment: String) {
        dao.insertReview(
            ReviewEntity(
                listingId = listingId,
                bookingId = bookingId,
                reviewerName = reviewerName.ifBlank { "Verified Customer" },
                rating = rating.coerceIn(1, 5),
                comment = comment.trim()
            )
        )
    }

    suspend fun replyToReview(reviewId: Long, reply: String) {
        dao.replyToReview(reviewId, reply.trim())
    }

    suspend fun updateCommissionRule(rule: CommissionRuleEntity) {
        dao.upsertCommissionRule(rule.copy(updatedAt = System.currentTimeMillis()))
        dao.insertAuditLog(
            AdminAuditLogEntity(
                actionTitle = "Commission Policy Updated",
                targetEntity = rule.moduleName,
                detail = "Commission: ${rule.commissionPct}%, Fixed: ₹${rule.fixedFeeInr}, COD: ${rule.codAllowed}"
            )
        )
    }

    suspend fun fileDispute(referenceId: Long, type: String, subject: String, details: String) {
        dao.insertDispute(
            DisputeTicketEntity(
                referenceId = referenceId,
                ticketType = type,
                subject = subject.trim(),
                details = details.trim()
            )
        )
    }

    suspend fun resolveDispute(id: Long, status: String, resolutionNote: String) {
        dao.updateDisputeStatus(id, status, resolutionNote.trim())
        dao.insertAuditLog(
            AdminAuditLogEntity(
                actionTitle = "Dispute Updated",
                targetEntity = "Ticket #$id",
                detail = "Status -> $status ($resolutionNote)"
            )
        )
    }

    suspend fun clearLegacySampleRecordsIfPresent() {
        dao.clearDevSampleBookings()
        dao.clearDevSampleListings()
    }
}
