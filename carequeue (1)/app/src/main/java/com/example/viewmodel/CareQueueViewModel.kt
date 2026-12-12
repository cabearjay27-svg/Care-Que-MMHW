package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CareQueueRepository
import com.example.model.AdminStaff
import com.example.model.DutyLog
import com.example.model.EntryChoice
import com.example.model.HospitalService
import com.example.model.PatientAccount
import com.example.model.PatientType
import com.example.model.PriorityLevel
import com.example.model.QueueStatus
import com.example.model.QueueTicket
import com.example.model.ServiceQueueSummary
import com.example.model.SystemSettings
import com.example.model.VerificationStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ActiveDestination {
    PORTAL_HUB,
    ADMIN_GATE,
    CREATE_ACCOUNT,
    PATIENT_PANEL,
    ADMIN_PANEL
}

class CareQueueViewModel(
    private val repository: CareQueueRepository,
    val currentUserId: String,
    initialChoice: EntryChoice?
) : ViewModel() {

    private val _destination = MutableStateFlow(
        when (initialChoice) {
            EntryChoice.ADMIN_LOGIN -> ActiveDestination.ADMIN_PANEL
            EntryChoice.PATIENT_LOGIN -> ActiveDestination.PATIENT_PANEL
            EntryChoice.CREATE_ACCOUNT -> ActiveDestination.CREATE_ACCOUNT
            null -> ActiveDestination.PORTAL_HUB
        }
    )
    val destination: StateFlow<ActiveDestination> = _destination.asStateFlow()

    private val _activeAdmin = MutableStateFlow<AdminStaff?>(null)
    val activeAdmin: StateFlow<AdminStaff?> = _activeAdmin.asStateFlow()

    private val _activeDutyLogId = MutableStateFlow("")
    val activeDutyLogId: StateFlow<String> = _activeDutyLogId.asStateFlow()

    private val _isAdminSessionActive = MutableStateFlow(false)
    val isAdminSessionActive: StateFlow<Boolean> = _isAdminSessionActive.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun <T> Flow<T>.toUiState(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "$tag stream failed", rootError)
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val patientProfileState: StateFlow<UiState<PatientAccount?>> =
        repository.observePatientProfile(currentUserId)
            .toUiState("PatientProfile", "Failed to load patient profile")

    val myTicketsState: StateFlow<UiState<List<QueueTicket>>> =
        repository.observeMyTickets(currentUserId)
            .toUiState("MyTickets", "Failed to load your queue tickets")

    val serviceSummariesState: StateFlow<UiState<List<ServiceQueueSummary>>> =
        repository.observeServiceSummaries()
            .toUiState("ServiceSummaries", "Failed to load queue counters")

    val systemSettingsState: StateFlow<UiState<SystemSettings>> =
        repository.observeSystemSettings()
            .toUiState("SystemSettings", "Failed to load system settings")

    @OptIn(ExperimentalCoroutinesApi::class)
    val allQueuesState: StateFlow<UiState<List<QueueTicket>>> =
        _isAdminSessionActive.flatMapLatest { active ->
            if (!active) flowOf(emptyList()) else repository.observeAllQueues()
        }.toUiState("AllQueues", "Failed to load hospital queues")

    @OptIn(ExperimentalCoroutinesApi::class)
    val allPatientsState: StateFlow<UiState<List<PatientAccount>>> =
        _isAdminSessionActive.flatMapLatest { active ->
            if (!active) flowOf(emptyList()) else repository.observeAllPatients()
        }.toUiState("AllPatients", "Failed to load registered patients")

    @OptIn(ExperimentalCoroutinesApi::class)
    val dutyLogsState: StateFlow<UiState<List<DutyLog>>> =
        _isAdminSessionActive.flatMapLatest { active ->
            if (!active) flowOf(emptyList()) else repository.observeDutyLogs()
        }.toUiState("DutyLogs", "Failed to load duty logs")

    fun navigateTo(dest: ActiveDestination) {
        _destination.value = dest
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun savePatientAccount(
        fullName: String,
        patientType: PatientType,
        idNumber: String?,
        idPhotoPreview: String?,
        idPhotoName: String?,
        contactNumber: String?,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.savePatientAccount(
                fullName = fullName,
                patientType = patientType,
                idNumber = idNumber,
                idPhotoPreview = idPhotoPreview,
                idPhotoName = idPhotoName,
                contactNumber = contactNumber
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Account synced! Welcome, $fullName."
                _destination.value = ActiveDestination.PATIENT_PANEL
                onSaved()
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save patient account"
            }
        }
    }

    fun joinQueue(
        service: HospitalService,
        patientAccount: PatientAccount,
        appointmentSlot: String?,
        notes: String?,
        priorityLaneEnabled: Boolean,
        onIssued: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinQueue(
                service = service,
                patientAccount = patientAccount,
                appointmentSlot = appointmentSlot,
                notes = notes,
                priorityLaneEnabled = priorityLaneEnabled
            )
            _isBusy.value = false
            result.onSuccess { ticketNum ->
                _actionMessage.value = "Ticket $ticketNum issued for ${service.name}"
                onIssued(ticketNum)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Could not join queue"
            }
        }
    }

    fun cancelOwnTicket(ticket: QueueTicket) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.cancelOwnTicket(ticket)
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Ticket ${ticket.ticketNumber} cancelled."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to cancel ticket"
            }
        }
    }

    fun verifyAndEnterAdmin(staffName: String, companyId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.signInAsAdminWithDutyLog(staffName, companyId)
            _isBusy.value = false
            result.onSuccess { (admin, logId) ->
                _activeAdmin.value = admin
                _activeDutyLogId.value = logId
                _isAdminSessionActive.value = true
                _destination.value = ActiveDestination.ADMIN_PANEL
                _actionMessage.value = "Duty shift started & recorded for ${admin.staffName}"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Admin verification failed"
            }
        }
    }

    suspend fun endAdminDutyShift() {
        val logId = _activeDutyLogId.value
        _isAdminSessionActive.value = false
        _activeAdmin.value = null
        _activeDutyLogId.value = ""
        if (logId.isNotBlank()) {
            repository.recordAdminLogout(logId)
        }
    }

    fun exitAdminToPortalHub(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                endAdminDutyShift()
            }
            _destination.value = ActiveDestination.PORTAL_HUB
            onComplete()
        }
    }

    fun adminUpdateQueue(
        ticket: QueueTicket,
        status: QueueStatus,
        priority: PriorityLevel,
        queueOrder: Long,
        assignedCounter: String?,
        notes: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminUpdateQueueTicket(
                ticket = ticket,
                newStatus = status,
                newPriority = priority,
                newQueueOrder = queueOrder,
                assignedCounter = assignedCounter,
                notes = notes
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Updated ticket ${ticket.ticketNumber}"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update queue"
            }
        }
    }

    fun adminCreateTestTicket(
        patientName: String,
        patientType: PatientType,
        service: HospitalService,
        notes: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminCreateTestQueueTicket(patientName, patientType, service, notes)
            _isBusy.value = false
            result.onSuccess { num ->
                _actionMessage.value = "Added test ticket $num to ${service.name}"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to create test ticket"
            }
        }
    }

    fun adminUpdatePatient(
        patient: PatientAccount,
        newType: PatientType,
        newVerification: VerificationStatus,
        accountActive: Boolean,
        notes: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminUpdatePatientUser(
                patient = patient,
                newType = newType,
                newVerification = newVerification,
                accountActive = accountActive,
                notes = notes
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "Updated ${patient.fullName}"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update patient"
            }
        }
    }

    fun adminSaveSystemSettings(
        peakHoursLabel: String,
        priorityLaneEnabled: Boolean,
        walkInOpen: Boolean,
        maxDailyPerService: Long,
        appointmentGraceMinutes: Long,
        announcementBanner: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminUpdateSystemSettings(
                peakHoursLabel = peakHoursLabel,
                priorityLaneEnabled = priorityLaneEnabled,
                walkInOpen = walkInOpen,
                maxDailyPerService = maxDailyPerService,
                appointmentGraceMinutes = appointmentGraceMinutes,
                announcementBanner = announcementBanner
            )
            _isBusy.value = false
            result.onSuccess {
                _actionMessage.value = "System settings saved"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to save settings"
            }
        }
    }

    fun adminSetDepartmentAvailable(service: HospitalService, available: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adminSetDepartmentAvailability(service, available)
            _isBusy.value = false
            result.onSuccess {
                val label = if (available) "Available" else "Not Available"
                _actionMessage.value = "${service.name} marked $label"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to update department availability"
            }
        }
    }

    private companion object {
        const val TAG = "CareQueueVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
