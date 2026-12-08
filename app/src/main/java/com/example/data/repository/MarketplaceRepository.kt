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
        isHindi: Boolean
    ): Long {
        val cloudKey = "osm_${osmPlace.osmId}"
        val existing = dao.getListingByCloudId(cloudKey)
        if (existing != null) return existing.id
        val entity = osmPlace.toListingEntity(anchorLocation, isHindi)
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
        couponCode: String
    ): PricingBreakdown {
        val rule = dao.getCommissionRule(listing.moduleId)
        val commissionPct = rule?.commissionPct ?: MarketplaceModule.fromId(listing.moduleId).defaultCommissionPct
        val fixedFee = rule?.fixedFeeInr ?: 0.0
        val gstPct = rule?.gstPct ?: 18.0

        val units = quantityOrUnits.coerceAtLeast(1)
        val base = listing.priceInr * units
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
        couponCode: String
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
            val pricing = calculatePricing(listing, units, couponCode)
            val otp = Random.nextInt(1000, 9999).toString()
            val isProduct = listing.moduleId == MarketplaceModule.BUY_SELL.id
            val isInstant = listing.bookingMode == "INSTANT"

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
                deliveryNotes = deliveryNotes,
                couponCode = couponCode.trim(),
                isDevSample = listing.isDevSample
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

    /**
     * Explicit Development-Mode Sample Pack only (never seeded automatically in production).
     * Clearly tagged with `isDevSample = true` so UI displays a DEV SAMPLE badge.
     */
    suspend fun seedDevelopmentSampleData() {
        val bilaspur = IndiaLocationDirectory.locations.first { it.cityOrVillage == "Bilaspur" && it.stateOrUt == "Chhattisgarh" }
        val raipur = IndiaLocationDirectory.locations.first { it.cityOrVillage == "Raipur" }
        val jaipur = IndiaLocationDirectory.locations.first { it.cityOrVillage == "Jaipur" }
        val bengaluru = IndiaLocationDirectory.locations.first { it.cityOrVillage == "Bengaluru" }
        val delhi = IndiaLocationDirectory.locations.first { it.pinCode == "110001" }

        val samples = listOf(
            ListingEntity(
                moduleId = MarketplaceModule.HUMAN_SERVICES.id,
                subcategory = "Personal Drivers",
                title = "अनुभवी हाईवे और सिटी कार ड्राइवर (SUV/सेडान)",
                description = "8 साल का सुरक्षित ड्राइविंग अनुभव, वैध LMV कमर्शियल लाइसेंस। घंटे, पूरे दिन या साप्ताहिक बुकिंग उपलब्ध।",
                ownerName = "डेमो: राजेश वर्मा",
                ownerRole = "सेवा प्रदाता",
                priceInr = 250.0,
                billingUnit = "प्रति घंटा",
                depositInr = 0.0,
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                tehsil = bilaspur.tehsil,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude,
                longitude = bilaspur.longitude,
                serviceRadiusKm = 35,
                codEligible = true,
                bookingMode = "REQUEST_TO_BOOK",
                workingHours = "सुबह 06:00 - रात 10:00",
                experienceYears = 8,
                certificateOrLicence = "LMV-TR कमर्शियल लाइसेंस (डेमो प्रीव्यू)",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.HUMAN_SERVICES.id,
                subcategory = "Plumbers",
                title = "तुरंत प्लंबिंग, नल फिटिंग व टंकी रिपेयर",
                description = "लीकेज मरम्मत, मोटर पाइपलाइन, बाथरूम फिटिंग और वॉटर टैंक सफाई 5 किमी के अंदर।",
                ownerName = "डेमो: मनोज साहू",
                ownerRole = "सेवा प्रदाता",
                priceInr = 350.0,
                billingUnit = "प्रति विज़िट",
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude + 0.012,
                longitude = bilaspur.longitude + 0.009,
                serviceRadiusKm = 15,
                codEligible = true,
                bookingMode = "INSTANT",
                experienceYears = 6,
                certificateOrLicence = "ITI प्लंबिंग प्रमाणपत्र (डेमो प्रीव्यू)",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.PROPERTY.id,
                subcategory = "Rooms",
                title = "फर्निश्ड AC स्टूडियो कमरा (व्यापार विहार)",
                description = "साफ-सुथरा 1RK कमरा, Wi-Fi, RO पानी, पावर बैकअप और पार्किंग सुविधा। दैनिक व मासिक किराया उपलब्ध।",
                ownerName = "डेमो: सुनीता तिवारी",
                ownerRole = "प्रॉपर्टी मालिक",
                priceInr = 950.0,
                billingUnit = "प्रति दिन",
                depositInr = 1000.0,
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude - 0.008,
                longitude = bilaspur.longitude + 0.004,
                serviceRadiusKm = 50,
                codEligible = false,
                bookingMode = "REQUEST_TO_BOOK",
                amenitiesCsv = "Wi-Fi, AC, RO पानी, पार्किंग, CCTV",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.AGRICULTURE.id,
                subcategory = "Tractor Operators",
                title = "45HP ट्रैक्टर व रोटावेटर (ऑपरेटर सहित)",
                description = "खेत जुताई, रोटावेटर और कृषि माल ढुलाई के लिए बिलासपुर व बिल्हा क्षेत्र में उपलब्ध।",
                ownerName = "डेमो: किशन एग्रो सेवा",
                ownerRole = "मशीन मालिक",
                priceInr = 750.0,
                billingUnit = "प्रति घंटा",
                depositInr = 500.0,
                transportFeeInr = 200.0,
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude + 0.03,
                longitude = bilaspur.longitude - 0.02,
                serviceRadiusKm = 40,
                codEligible = true,
                operatorIncluded = true,
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.BUY_SELL.id,
                subcategory = "Laptops",
                title = "बिज़नेस लैपटॉप (16GB RAM / 512GB SSD) - वारंटी सहित",
                description = "टेस्टेड A-ग्रेड लैपटॉप, ओरिजिनल चार्जर, GST बिल और 6 महीने की सेलर वारंटी। COD उपलब्ध।",
                ownerName = "डेमो: भारत टेक हब",
                ownerRole = "विक्रेता",
                priceInr = 24500.0,
                billingUnit = "प्रति पीस",
                conditionLabel = "Used - Like New",
                brand = "ThinkPad",
                stockQty = 5,
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude + 0.018,
                longitude = bilaspur.longitude - 0.012,
                serviceRadiusKm = 50,
                codEligible = true,
                bookingMode = "INSTANT",
                warrantyInfo = "6 महीने हार्डवेयर वारंटी",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.DELIVERY_LOGISTICS.id,
                subcategory = "Mini Truck Booking",
                title = "टाटा एस मिनी ट्रक — घर शिफ्टिंग व सामान ट्रांसपोर्ट",
                description = "शहर और ज़िले के अंदर 750 किलो तक सामान ढुलाई, हेल्पर सहायता और OTP डिलीवरी पुष्टि के साथ।",
                ownerName = "डेमो: सेठी लॉजिस्टिक्स",
                ownerRole = "डिलीवरी पार्टनर",
                priceInr = 650.0,
                billingUnit = "प्रति ट्रिप",
                transportFeeInr = 100.0,
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude - 0.015,
                longitude = bilaspur.longitude - 0.01,
                serviceRadiusKm = 50,
                codEligible = true,
                bookingMode = "REQUEST_TO_BOOK",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.VEHICLES.id,
                subcategory = "Cars",
                title = "कॉम्पैक्ट SUV कार किराया (सेल्फ-ड्राइव / ड्राइवर)",
                description = "कंप्रीहेंसिव बीमा, FASTag और 250 किमी/दिन लिमिट के साथ साफ SUV कार।",
                ownerName = "डेमो: हरप्रीत मोटर्स",
                ownerRole = "वाहन मालिक",
                priceInr = 2200.0,
                billingUnit = "प्रति दिन",
                depositInr = 3000.0,
                stateOrUt = raipur.stateOrUt,
                district = raipur.district,
                cityOrVillage = raipur.cityOrVillage,
                pinCode = raipur.pinCode,
                latitude = raipur.latitude,
                longitude = raipur.longitude,
                serviceRadiusKm = 50,
                codEligible = false,
                fuelPolicy = "फुल-टू-फुल पेट्रोल",
                mileageRules = "250 किमी/दिन शामिल; अतिरिक्त ₹12/किमी",
                certificateOrLicence = "रेंटल परमिट व बीमा (डेमो प्रीव्यू)",
                verificationStatus = "DEV_SAMPLE",
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.EVENTS.id,
                subcategory = "Photographers",
                title = "वेडिंग व इवेंट फोटोग्राफर + 4K ड्रोन टीम",
                description = "शादी, जन्मदिन व कॉर्पोरेट इवेंट के लिए कैंडिड फोटोग्राफी और एडिटेड वीडियो पैकेज।",
                ownerName = "डेमो: कलामंच स्टूडियो",
                ownerRole = "सेवा प्रदाता",
                priceInr = 4500.0,
                billingUnit = "हाफ-डे",
                depositInr = 500.0,
                stateOrUt = jaipur.stateOrUt,
                district = jaipur.district,
                cityOrVillage = jaipur.cityOrVillage,
                pinCode = jaipur.pinCode,
                latitude = jaipur.latitude,
                longitude = jaipur.longitude,
                serviceRadiusKm = 50,
                codEligible = false,
                bookingMode = "REQUEST_TO_BOOK",
                verificationStatus = "DEV_SAMPLE",
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.BUY_SELL.id,
                subcategory = "Mobiles",
                title = "5G स्मार्टफोन 8GB/128GB (बिल व बॉक्स सहित)",
                description = "सुपर AMOLED डिस्प्ले, 5000mAh बैटरी, 10 महीने पुरानी कंडीशन, कैश ऑन डिलीवरी उपलब्ध।",
                ownerName = "डेमो: अरविंद डिजिटल",
                ownerRole = "विक्रेता",
                priceInr = 12800.0,
                billingUnit = "प्रति पीस",
                conditionLabel = "Used - Like New",
                brand = "Galaxy",
                stockQty = 3,
                stateOrUt = bengaluru.stateOrUt,
                district = bengaluru.district,
                cityOrVillage = bengaluru.cityOrVillage,
                pinCode = bengaluru.pinCode,
                latitude = bengaluru.latitude,
                longitude = bengaluru.longitude,
                serviceRadiusKm = 50,
                codEligible = true,
                bookingMode = "INSTANT",
                verificationStatus = "DEV_SAMPLE",
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.PROFESSIONAL.id,
                subcategory = "Chartered Accountants",
                title = "GST रजिस्ट्रेशन, ITR और व्यापार सलाह",
                description = "छोटे दुकानदारों व MSME के लिए 1 घंटे की ऑनलाइन/ऑफलाइन टैक्स व GST सलाह।",
                ownerName = "डेमो: मेहता एंड एसोसिएट्स",
                ownerRole = "पेशेवर",
                priceInr = 1200.0,
                billingUnit = "प्रति सेशन",
                stateOrUt = delhi.stateOrUt,
                district = delhi.district,
                cityOrVillage = delhi.cityOrVillage,
                pinCode = delhi.pinCode,
                latitude = delhi.latitude,
                longitude = delhi.longitude,
                serviceRadiusKm = 50,
                codEligible = false,
                bookingMode = "SCHEDULED",
                certificateOrLicence = "ICAI पंजीकृत (डेमो प्रीव्यू)",
                verificationStatus = "DEV_SAMPLE",
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.PROPERTY.id,
                subcategory = "Houses",
                title = "2BHK स्वतंत्र किराए का घर (सिविल लाइंस)",
                description = "परिवारों के लिए हवादार 2 बेडरूम घर, कार पार्किंग, 24x7 पानी, मॉड्यूलर किचन। सीधे मैप पर पिन देख कर बुक करें।",
                ownerName = "डेमो: शर्मा निवास",
                ownerRole = "प्रॉपर्टी मालिक",
                priceInr = 11500.0,
                billingUnit = "प्रति माह",
                depositInr = 11500.0,
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude + 0.009,
                longitude = bilaspur.longitude - 0.011,
                serviceRadiusKm = 50,
                codEligible = false,
                bookingMode = "REQUEST_TO_BOOK",
                amenitiesCsv = "2BHK, कार पार्किंग, 24x7 पानी, बालकनी",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.RESTAURANTS.id,
                subcategory = "Hotels & Rooms",
                title = "ग्रैंड अमराई बुटीक होटल व डीलक्स रूम",
                description = "AC डीलक्स कमरा, मुफ़्त नाश्ता, हाई-स्पीड Wi-Fi व तुरंत चेक-इन। रेलवे स्टेशन से 1.5 किमी।",
                ownerName = "डेमो: होटल अमराई",
                ownerRole = "बिज़नेस मालिक",
                priceInr = 1850.0,
                billingUnit = "प्रति रात",
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude + 0.004,
                longitude = bilaspur.longitude + 0.014,
                serviceRadiusKm = 50,
                codEligible = true,
                bookingMode = "INSTANT",
                workingHours = "24 घंटे चेक-इन",
                amenitiesCsv = "AC, फ्री ब्रेकफास्ट, Wi-Fi, रूम सर्विस",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.RESTAURANTS.id,
                subcategory = "Restaurants & Family Dining",
                title = "केसरिया रसोई फैमिली रेस्टोरेंट • टेबल व थाली बुकिंग",
                description = "शुद्ध शाकाहारी भारतीय थाली, फैमिली डाइनिंग टेबल रिजर्वेशन और ताज़ा टिफिन पैक सुविधा।",
                ownerName = "डेमो: केसरिया रसोई",
                ownerRole = "बिज़नेस मालिक",
                priceInr = 260.0,
                billingUnit = "प्रति थाली",
                stateOrUt = bilaspur.stateOrUt,
                district = bilaspur.district,
                cityOrVillage = bilaspur.cityOrVillage,
                pinCode = bilaspur.pinCode,
                latitude = bilaspur.latitude - 0.011,
                longitude = bilaspur.longitude + 0.011,
                serviceRadiusKm = 30,
                codEligible = true,
                bookingMode = "INSTANT",
                workingHours = "सुबह 11:00 - रात 11:00",
                amenitiesCsv = "AC डाइनिंग, टेबल बुकिंग, शुद्ध शाकाहारी, टिफिन",
                verificationStatus = "DEV_SAMPLE",
                isFeatured = true,
                isDevSample = true
            ),
            ListingEntity(
                moduleId = MarketplaceModule.RESTAURANTS.id,
                subcategory = "Hotels & Rooms",
                title = "राजपुताना हेरिटेज हवेली होटल (जयपुर)",
                description = "गुलाबी नगरी केंद्र के पास पारंपरिक कमरा, रूफटॉप रेस्टोरेंट और फैमिली स्टे पैकेज।",
                ownerName = "डेमो: हवेली स्टे जयपुर",
                ownerRole = "बिज़नेस मालिक",
                priceInr = 2400.0,
                billingUnit = "प्रति रात",
                stateOrUt = jaipur.stateOrUt,
                district = jaipur.district,
                cityOrVillage = jaipur.cityOrVillage,
                pinCode = jaipur.pinCode,
                latitude = jaipur.latitude + 0.01,
                longitude = jaipur.longitude - 0.01,
                serviceRadiusKm = 60,
                codEligible = true,
                bookingMode = "REQUEST_TO_BOOK",
                amenitiesCsv = "रूफटॉप डाइनिंग, AC, पार्किंग, गाइड सहायता",
                verificationStatus = "DEV_SAMPLE",
                isDevSample = true
            )
        )
        dao.insertListings(samples)
        dao.insertAuditLog(
            AdminAuditLogEntity(
                actionTitle = "डेमो प्रीव्यू लोड हुआ",
                targetEntity = "Listings",
                detail = "${samples.size} डेमो प्रीव्यू लिस्टिंग (DEV_SAMPLE) जोड़ी गईं।"
            )
        )
    }

    suspend fun clearDevelopmentSampleData() {
        dao.clearDevSampleBookings()
        dao.clearDevSampleListings()
        dao.insertAuditLog(
            AdminAuditLogEntity(
                actionTitle = "Dev Sample Pack Cleared",
                targetEntity = "Listings & Bookings",
                detail = "Removed all DEV_SAMPLE test records."
            )
        )
    }
}
