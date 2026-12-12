package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AdminStaff
import com.example.model.DutyLog
import com.example.model.DutyStatus
import com.example.model.HospitalCatalog
import com.example.model.HospitalService
import com.example.model.PatientAccount
import com.example.model.PatientType
import com.example.model.PriorityLevel
import com.example.model.QueueStatus
import com.example.model.QueueTicket
import com.example.model.ServiceQueueSummary
import com.example.model.SystemSettings
import com.example.model.VerificationStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class CareQueueRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(
        operation: OperationType,
        path: String,
        uid: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, operation, path)
        }
        throw error
    }

    fun observePatientProfile(userId: String): Flow<PatientAccount?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "patients/$userId"
        emitAll(
            db.collection("patients").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PatientAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    fun observeMyTickets(userId: String): Flow<List<QueueTicket>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "queues"
        emitAll(
            db.collection("queues")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(QueueTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeServiceSummaries(): Flow<List<ServiceQueueSummary>> = flow {
        val uid = requireUserId()
        val path = "service_queues"
        emitAll(
            db.collection("service_queues")
                .snapshots()
                .map { snap ->
                    snap.documents.map { doc ->
                        ServiceQueueSummary(
                            id = doc.id,
                            serviceId = doc.getString("serviceId").orEmpty().ifBlank { doc.id },
                            serviceName = doc.getString("serviceName").orEmpty(),
                            nowServingNumber = doc.getString("nowServingNumber") ?: "--",
                            nextTicketSeq = doc.getLong("nextTicketSeq") ?: 0L,
                            waitingCount = doc.getLong("waitingCount") ?: 0L,
                            departmentAvailable = doc.getBoolean("departmentAvailable") ?: true,
                            updatedAt = doc.getTimestamp(
                                "updatedAt",
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        )
                    }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeSystemSettings(): Flow<SystemSettings> = flow {
        val uid = requireUserId()
        val path = "system_settings/config"
        emitAll(
            db.collection("system_settings").document("config")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(SystemSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: SystemSettings()
                    } else {
                        SystemSettings()
                    }
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    // Admin-only streams (collected only after admin session gate succeeds)
    fun observeAllQueues(): Flow<List<QueueTicket>> = flow {
        val uid = requireUserId()
        val path = "queues"
        emitAll(
            db.collection("queues")
                .snapshots()
                .map { snap ->
                    snap.toObjects(QueueTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<QueueTicket> { QueueStatus.fromRaw(it.status).ordinal }
                                .thenBy { PriorityLevel.fromRaw(it.priorityLevel).weight }
                                .thenBy { it.queueOrder }
                                .thenBy { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeAllPatients(): Flow<List<PatientAccount>> = flow {
        val uid = requireUserId()
        val path = "patients"
        emitAll(
            db.collection("patients")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PatientAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    fun observeDutyLogs(): Flow<List<DutyLog>> = flow {
        val uid = requireUserId()
        val path = "duty_logs"
        emitAll(
            db.collection("duty_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DutyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.loginAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun savePatientAccount(
        fullName: String,
        patientType: PatientType,
        idNumber: String?,
        idPhotoPreview: String?,
        idPhotoName: String?,
        contactNumber: String?
    ): Result<Unit> {
        var docPath = "patients/unauthenticated"
        return try {
            val uid = requireUserId()
            val trimmedName = fullName.trim()
            require(trimmedName.length in 2..100) { "Full name must be 2 to 100 characters." }

            docPath = "patients/$uid"
            val docRef = db.collection("patients").document(uid)
            val existing = docRef.get().await()

            val verificationStatus = when (patientType) {
                PatientType.NORMAL -> VerificationStatus.NOT_REQUIRED.name
                PatientType.PWD, PatientType.SENIOR_CITIZEN -> VerificationStatus.PENDING.name
            }

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to trimmedName,
                    "patientType" to patientType.name,
                    "idNumber" to idNumber?.trim()?.takeIf { it.isNotEmpty() },
                    "idPhotoPreview" to idPhotoPreview?.takeIf { it.isNotEmpty() && it.length <= 90000 },
                    "idPhotoName" to idPhotoName?.takeIf { it.isNotEmpty() },
                    "verificationStatus" to verificationStatus,
                    "contactNumber" to contactNumber?.trim()?.takeIf { it.isNotEmpty() },
                    "accountActive" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "fullName" to trimmedName,
                    "patientType" to patientType.name,
                    "verificationStatus" to verificationStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                idNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["idNumber"] = it }
                idPhotoPreview?.takeIf { it.isNotEmpty() && it.length <= 90000 }?.let { updates["idPhotoPreview"] = it }
                idPhotoName?.takeIf { it.isNotEmpty() }?.let { updates["idPhotoName"] = it }
                contactNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["contactNumber"] = it }
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinQueue(
        service: HospitalService,
        patientAccount: PatientAccount,
        appointmentSlot: String?,
        notes: String?,
        priorityLaneEnabled: Boolean
    ): Result<String> {
        var path = "queues"
        return try {
            val uid = requireUserId()
            val patientType = PatientType.fromRaw(patientAccount.patientType)
            val priorityLevel = when {
                service.isEmergency -> PriorityLevel.EMERGENCY
                priorityLaneEnabled && patientType.isPriority -> PriorityLevel.PRIORITY_PWD_SENIOR
                else -> PriorityLevel.STANDARD
            }

            val summaryRef = db.collection("service_queues").document(service.id)
            val ticketRef = db.collection("queues").document()
            path = ticketRef.path

            val issuedTicketNumber = db.runTransaction { transaction ->
                val summarySnap = transaction.get(summaryRef)
                if (summarySnap.exists() && summarySnap.getBoolean("departmentAvailable") == false) {
                    throw IllegalStateException(
                        "${service.name} is currently disabled and unavailable for all patients, including PWD and Senior Citizens."
                    )
                }
                val nextSeq = if (summarySnap.exists()) {
                    ((summarySnap.getLong("nextTicketSeq") ?: 0L) + 1L)
                } else {
                    1L
                }
                val currentWaiting = if (summarySnap.exists()) {
                    (summarySnap.getLong("waitingCount") ?: 0L)
                } else {
                    0L
                }
                val nowServing = if (summarySnap.exists()) {
                    summarySnap.getString("nowServingNumber") ?: "--"
                } else {
                    "--"
                }

                val ticketNum = "${service.prefix}-${nextSeq.toString().padStart(3, '0')}"

                val summaryPayload = mapOf(
                    "serviceId" to service.id,
                    "serviceName" to service.name,
                    "nowServingNumber" to nowServing,
                    "nextTicketSeq" to nextSeq,
                    "waitingCount" to (currentWaiting + 1L),
                    "departmentAvailable" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (summarySnap.exists()) {
                    transaction.update(
                        summaryRef,
                        mapOf(
                            "nextTicketSeq" to nextSeq,
                            "waitingCount" to (currentWaiting + 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(summaryRef, summaryPayload)
                }

                val queueOrderValue = when (priorityLevel) {
                    PriorityLevel.EMERGENCY -> nextSeq
                    PriorityLevel.PRIORITY_PWD_SENIOR -> 1000L + nextSeq
                    PriorityLevel.STANDARD -> 10000L + nextSeq
                }

                val ticketPayload = mapOf(
                    "userId" to uid,
                    "patientName" to patientAccount.fullName.ifBlank { "Patient" },
                    "patientType" to patientType.name,
                    "serviceId" to service.id,
                    "serviceName" to service.name,
                    "serviceCategory" to service.category.name,
                    "ticketNumber" to ticketNum,
                    "queueOrder" to queueOrderValue,
                    "priorityLevel" to priorityLevel.name,
                    "status" to QueueStatus.WAITING.name,
                    "appointmentSlot" to appointmentSlot?.trim()?.takeIf { it.isNotEmpty() },
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                transaction.set(ticketRef, ticketPayload)
                ticketNum
            }.await()

            Result.success(issuedTicketNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOwnTicket(ticket: QueueTicket): Result<Unit> {
        val docPath = "queues/${ticket.id}"
        return try {
            val uid = requireUserId()
            require(ticket.id.isNotBlank()) { "Ticket ID required" }
            check(ticket.userId == uid) { "Cannot cancel another user's ticket" }
            check(ticket.status == QueueStatus.WAITING.name) { "Only waiting tickets can be cancelled." }

            val ticketRef = db.collection("queues").document(ticket.id)
            val summaryRef = db.collection("service_queues").document(ticket.serviceId)

            db.runTransaction { transaction ->
                val summarySnap = transaction.get(summaryRef)
                if (summarySnap.exists()) {
                    val currentWaiting = summarySnap.getLong("waitingCount") ?: 0L
                    transaction.update(
                        summaryRef,
                        mapOf(
                            "waitingCount" to maxOf(0L, currentWaiting - 1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                transaction.update(
                    ticketRef,
                    mapOf(
                        "status" to QueueStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun signInAsAdminWithDutyLog(staffName: String, companyId: String): Result<Pair<AdminStaff, String>> {
        var path = "admins"
        return try {
            val uid = requireUserId()
            val cleanName = staffName.trim()
            val cleanCompanyId = companyId.trim().uppercase()
            require(cleanName.length in 2..100) { "Staff name must be at least 2 characters." }
            require(cleanCompanyId.length in 2..40) { "Company ID must be at least 2 characters." }

            val adminRef = db.collection("admins").document(uid)
            path = adminRef.path
            val existingAdmin = adminRef.get().await()
            if (!existingAdmin.exists()) {
                adminRef.set(
                    mapOf(
                        "userId" to uid,
                        "staffName" to cleanName,
                        "companyId" to cleanCompanyId,
                        "role" to "ADMIN",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                adminRef.update(
                    mapOf(
                        "staffName" to cleanName,
                        "companyId" to cleanCompanyId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Create immutable login duty log entry
            val logRef = db.collection("duty_logs").document()
            path = logRef.path
            logRef.set(
                mapOf(
                    "adminUid" to uid,
                    "staffName" to cleanName,
                    "companyId" to cleanCompanyId,
                    "status" to DutyStatus.ON_DUTY.name,
                    "loginAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val adminModel = AdminStaff(
                id = uid,
                userId = uid,
                staffName = cleanName,
                companyId = cleanCompanyId,
                role = "ADMIN"
            )
            Result.success(adminModel to logRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordAdminLogout(dutyLogId: String): Result<Unit> {
        if (dutyLogId.isBlank()) return Result.success(Unit)
        val path = "duty_logs/$dutyLogId"
        return try {
            requireUserId()
            val logRef = db.collection("duty_logs").document(dutyLogId)
            val snap = logRef.get().await()
            if (snap.exists() && snap.getString("status") == DutyStatus.ON_DUTY.name) {
                logRef.update(
                    mapOf(
                        "status" to DutyStatus.COMPLETED.name,
                        "logoutAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateQueueTicket(
        ticket: QueueTicket,
        newStatus: QueueStatus,
        newPriority: PriorityLevel,
        newQueueOrder: Long,
        assignedCounter: String?,
        notes: String?
    ): Result<Unit> {
        val path = "queues/${ticket.id}"
        return try {
            requireUserId()
            require(ticket.id.isNotBlank()) { "Ticket ID required" }

            val ticketRef = db.collection("queues").document(ticket.id)
            val summaryRef = db.collection("service_queues").document(ticket.serviceId)
            val serviceName = HospitalCatalog.findById(ticket.serviceId)?.name ?: ticket.serviceName

            db.runTransaction { transaction ->
                val summarySnap = transaction.get(summaryRef)
                val wasWaiting = ticket.status == QueueStatus.WAITING.name
                val nowWaiting = newStatus == QueueStatus.WAITING
                val currentWaiting = if (summarySnap.exists()) (summarySnap.getLong("waitingCount") ?: 0L) else 0L
                val nextWaiting = when {
                    wasWaiting && !nowWaiting -> maxOf(0L, currentWaiting - 1L)
                    !wasWaiting && nowWaiting -> currentWaiting + 1L
                    else -> currentWaiting
                }
                val currentServing = if (summarySnap.exists()) (summarySnap.getString("nowServingNumber") ?: "--") else "--"
                val nextServing = if (newStatus == QueueStatus.SERVING) ticket.ticketNumber else currentServing

                if (summarySnap.exists()) {
                    transaction.update(
                        summaryRef,
                        mapOf(
                            "nowServingNumber" to nextServing,
                            "waitingCount" to nextWaiting,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        summaryRef,
                        mapOf(
                            "serviceId" to ticket.serviceId,
                            "serviceName" to serviceName,
                            "nowServingNumber" to nextServing,
                            "nextTicketSeq" to 1L,
                            "waitingCount" to nextWaiting,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val updates = mutableMapOf<String, Any>(
                    "status" to newStatus.name,
                    "priorityLevel" to newPriority.name,
                    "queueOrder" to newQueueOrder.coerceIn(0L, 1000000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                assignedCounter?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["assignedCounter"] = it }
                notes?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["notes"] = it }
                transaction.update(ticketRef, updates)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminCreateTestQueueTicket(
        patientName: String,
        patientType: PatientType,
        service: HospitalService,
        notes: String?
    ): Result<String> {
        val dummyAccount = PatientAccount(
            userId = auth.currentUser?.uid ?: "",
            fullName = patientName.trim().ifBlank { "Walk-In Test Patient" },
            patientType = patientType.name
        )
        return joinQueue(
            service = service,
            patientAccount = dummyAccount,
            appointmentSlot = if (service.category.name == "APPOINTMENT") "08:00 AM Opening" else null,
            notes = notes,
            priorityLaneEnabled = true
        )
    }

    suspend fun adminUpdatePatientUser(
        patient: PatientAccount,
        newType: PatientType,
        newVerification: VerificationStatus,
        accountActive: Boolean,
        notes: String?
    ): Result<Unit> {
        val path = "patients/${patient.id}"
        return try {
            requireUserId()
            require(patient.id.isNotBlank()) { "Patient document ID required" }
            val updates = mutableMapOf<String, Any>(
                "patientType" to newType.name,
                "verificationStatus" to newVerification.name,
                "accountActive" to accountActive,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            notes?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["notes"] = it }
            db.collection("patients").document(patient.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateSystemSettings(
        peakHoursLabel: String,
        priorityLaneEnabled: Boolean,
        walkInOpen: Boolean,
        maxDailyPerService: Long,
        appointmentGraceMinutes: Long,
        announcementBanner: String
    ): Result<Unit> {
        val path = "system_settings/config"
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "peakHoursLabel" to peakHoursLabel.trim().ifBlank { "8:00 AM - 11:00 AM" },
                "priorityLaneEnabled" to priorityLaneEnabled,
                "walkInOpen" to walkInOpen,
                "maxDailyPerService" to maxDailyPerService.coerceIn(10L, 5000L),
                "appointmentGraceMinutes" to appointmentGraceMinutes.coerceIn(5L, 180L),
                "announcementBanner" to announcementBanner.trim().take(400),
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("system_settings").document("config").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetDepartmentAvailability(
        service: HospitalService,
        available: Boolean
    ): Result<Unit> {
        val path = "service_queues/${service.id}"
        return try {
            requireUserId()
            val summaryRef = db.collection("service_queues").document(service.id)
            val snap = summaryRef.get().await()
            if (snap.exists()) {
                summaryRef.update(
                    mapOf(
                        "departmentAvailable" to available,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                summaryRef.set(
                    mapOf(
                        "serviceId" to service.id,
                        "serviceName" to service.name,
                        "nowServingNumber" to "--",
                        "nextTicketSeq" to 0L,
                        "waitingCount" to 0L,
                        "departmentAvailable" to available,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
