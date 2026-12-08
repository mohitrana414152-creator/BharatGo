package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.BookingOrderEntity
import com.example.data.local.ListingEntity
import com.example.data.local.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before syncing with BharatGo Cloud.")
    }

    private fun unwrapAndLogFirestoreError(
        error: Throwable,
        operation: OperationType,
        path: String,
        scopedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == scopedUid) {
            handleFirestoreError(ex, operation, path)
        }
    }

    fun observeActiveListings(): Flow<List<FirestoreListing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        emitAll(
            db.collection(path)
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndLogFirestoreError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeMyListings(): Flow<List<FirestoreListing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreListing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndLogFirestoreError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCustomerBookings(): Flow<List<FirestoreBooking>> = flow {
        val uid = requireUserId()
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("customerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndLogFirestoreError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeProviderBookings(): Flow<List<FirestoreBooking>> = flow {
        val uid = requireUserId()
        val path = "bookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("ownerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    unwrapAndLogFirestoreError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeUserProfile(): Flow<FirestoreUserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { doc ->
                    if (doc.exists()) {
                        doc.toObject(
                            FirestoreUserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    unwrapAndLogFirestoreError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(profile: UserProfileEntity): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = linkedMapOf<String, Any>(
                    "displayName" to profile.displayName.ifBlank { "BharatGo Member" }.take(80),
                    "activeRoleIdsCsv" to profile.activeRoleIdsCsv.ifBlank { "customer" }.take(200),
                    "preferredCity" to profile.preferredCity.ifBlank { "Bilaspur" }.take(80),
                    "preferredState" to profile.preferredState.ifBlank { "Chhattisgarh" }.take(80),
                    "preferredPinCode" to profile.preferredPinCode.ifBlank { "495001" }.take(12),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (profile.addressLine.isNotBlank()) updates["addressLine"] = profile.addressLine.take(240)
                if (profile.kycReferenceNote.isNotBlank()) updates["kycReferenceNote"] = profile.kycReferenceNote.take(160)
                if (profile.bankAccountMasked.isNotBlank()) updates["bankAccountMasked"] = profile.bankAccountMasked.take(120)
                docRef.update(updates).await()
            } else {
                val payload = linkedMapOf<String, Any>(
                    "ownerUid" to uid,
                    "displayName" to profile.displayName.ifBlank { "BharatGo Member" }.take(80),
                    "activeRoleIdsCsv" to profile.activeRoleIdsCsv.ifBlank { "customer" }.take(200),
                    "preferredCity" to profile.preferredCity.ifBlank { "Bilaspur" }.take(80),
                    "preferredState" to profile.preferredState.ifBlank { "Chhattisgarh" }.take(80),
                    "preferredPinCode" to profile.preferredPinCode.ifBlank { "495001" }.take(12),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (profile.addressLine.isNotBlank()) payload["addressLine"] = profile.addressLine.take(240)
                if (profile.kycReferenceNote.isNotBlank()) payload["kycReferenceNote"] = profile.kycReferenceNote.take(160)
                if (profile.bankAccountMasked.isNotBlank()) payload["bankAccountMasked"] = profile.bankAccountMasked.take(120)
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishListingToCloud(
        listing: ListingEntity,
        explicitDocId: String? = null
    ): Result<String> {
        var docPath = "listings"
        return try {
            val uid = requireUserId()
            val col = db.collection("listings")
            val docRef = if (!explicitDocId.isNullOrBlank()) col.document(explicitDocId) else col.document()
            docPath = docRef.path
            val existing = if (!explicitDocId.isNullOrBlank()) docRef.get().await() else null
            if (existing != null && existing.exists()) {
                return Result.success(docRef.id)
            }
            val payload = FirestoreListing.fromEntityToCreateMap(listing, uid)
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCloudListing(listing: ListingEntity): Result<Unit> {
        val cloudId = listing.cloudId
        if (cloudId.isBlank()) return Result.success(Unit)
        val docPath = "listings/$cloudId"
        return try {
            requireUserId()
            db.collection("listings").document(cloudId).update(
                mapOf(
                    "title" to listing.title.take(160),
                    "description" to listing.description.take(1000),
                    "priceInr" to listing.priceInr.coerceIn(1.0, 10_000_000.0),
                    "billingUnit" to listing.billingUnit.take(40),
                    "stockQty" to listing.stockQty.coerceIn(0, 100_000),
                    "active" to listing.isActive,
                    "amenitiesCsv" to listing.amenitiesCsv.take(300),
                    "workingHours" to listing.workingHours.take(80),
                    "latitude" to listing.latitude.coerceIn(-90.0, 90.0),
                    "longitude" to listing.longitude.coerceIn(-180.0, 180.0),
                    "cityOrVillage" to listing.cityOrVillage.take(80),
                    "district" to listing.district.take(80),
                    "stateOrUt" to listing.stateOrUt.take(80),
                    "pinCode" to listing.pinCode.take(12),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudListing(cloudId: String): Result<Unit> {
        if (cloudId.isBlank()) return Result.success(Unit)
        val docPath = "listings/$cloudId"
        return try {
            requireUserId()
            db.collection("listings").document(cloudId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createCloudBooking(
        booking: BookingOrderEntity,
        listing: ListingEntity
    ): Result<String> {
        var docPath = "bookings"
        return try {
            val uid = requireUserId()
            // Ensure parent listing exists in /listings/{listingId} so firestore.rules exists() check passes
            val resolvedListingCloudId = if (listing.cloudId.isNotBlank()) {
                listing.cloudId
            } else {
                publishListingToCloud(
                    listing,
                    explicitDocId = "bharatgo_${uid.take(8)}_${listing.id}"
                ).getOrThrow()
            }
            val resolvedOwnerUid = listing.ownerUid.ifBlank { uid }
            val docRef = db.collection("bookings").document()
            docPath = docRef.path
            val payload = FirestoreBooking.fromEntityToCreateMap(
                entity = booking,
                customerUid = uid,
                ownerUid = resolvedOwnerUid,
                cloudListingId = resolvedListingCloudId
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCloudBookingStatus(
        booking: BookingOrderEntity,
        newStatus: String
    ): Result<Unit> {
        if (booking.cloudId.isBlank()) return Result.success(Unit)
        val docPath = "bookings/${booking.cloudId}"
        return try {
            requireUserId()
            db.collection("bookings").document(booking.cloudId).update(
                mapOf(
                    "bookingStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun verifyCloudBookingOtp(
        booking: BookingOrderEntity,
        proofNote: String
    ): Result<Unit> {
        if (booking.cloudId.isBlank()) return Result.success(Unit)
        val docPath = "bookings/${booking.cloudId}"
        return try {
            requireUserId()
            val updates = linkedMapOf<String, Any>(
                "otpVerified" to true,
                "bookingStatus" to "COMPLETED",
                "paymentStatus" to if (booking.paymentMethod == "COD") "COD_COLLECTED" else "SETTLED_LOCAL",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val note = proofNote.ifBlank { booking.deliveryNotes }
            if (note.isNotBlank()) updates["deliveryNotes"] = note.take(500)
            db.collection("bookings").document(booking.cloudId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleCloudWishlist(cloudListingId: String, listingTitle: String, saved: Boolean): Result<Unit> {
        if (cloudListingId.isBlank()) return Result.success(Unit)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wishlist/$cloudListingId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("wishlist").document(cloudListingId)
            docPath = ref.path
            if (saved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "listingId" to cloudListingId,
                        "title" to listingTitle.ifBlank { "Saved Item" }.take(160),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
