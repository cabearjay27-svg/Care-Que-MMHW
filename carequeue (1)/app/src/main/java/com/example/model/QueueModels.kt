package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class EntryChoice {
    ADMIN_LOGIN,
    PATIENT_LOGIN,
    CREATE_ACCOUNT
}

enum class PatientType(val label: String, val shortBadge: String, val isPriority: Boolean) {
    NORMAL("Normal Patient", "Standard", false),
    SENIOR_CITIZEN("Senior Citizen", "Senior Priority", true),
    PWD("Person with Disability (PWD)", "PWD Priority", true);

    companion object {
        fun fromRaw(raw: String?): PatientType =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class VerificationStatus(val label: String) {
    NOT_REQUIRED("Standard Account"),
    PENDING("Pending Staff Verification"),
    VERIFIED("Verified Priority ID"),
    REJECTED("Verification Needs Update");

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: NOT_REQUIRED
    }
}

enum class ServiceCategory(
    val title: String,
    val seniorSubtitle: String,
    val queueTag: String
) {
    PEAK_MORNING(
        title = "High Queue (8–11 AM)",
        seniorSubtitle = "Most likely to have long queues from 8:00 AM to 11:00 AM.",
        queueTag = "Peak 8–11 AM"
    ),
    WALK_IN(
        title = "Walk-In Services",
        seniorSubtitle = "No appointment tag. Arrivals are random and queues can build up.",
        queueTag = "Walk-In"
    ),
    APPOINTMENT(
        title = "Appointment-Based",
        seniorSubtitle = "Scheduled at opening time. Please arrive early as waiting still happens.",
        queueTag = "Appointment"
    );

    companion object {
        fun fromRaw(raw: String?): ServiceCategory =
            entries.firstOrNull { it.name == raw } ?: PEAK_MORNING
    }
}

enum class PriorityLevel(val label: String, val weight: Int) {
    EMERGENCY("Emergency Urgent", 0),
    PRIORITY_PWD_SENIOR("PWD / Senior Priority", 1),
    STANDARD("Regular Queue", 2);

    companion object {
        fun fromRaw(raw: String?): PriorityLevel =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class QueueStatus(val label: String) {
    WAITING("Waiting"),
    SERVING("Now Serving"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): QueueStatus =
            entries.firstOrNull { it.name == raw } ?: WAITING
    }
}

enum class DutyStatus(val label: String) {
    ON_DUTY("Currently On Duty"),
    COMPLETED("Shift Ended");

    companion object {
        fun fromRaw(raw: String?): DutyStatus =
            entries.firstOrNull { it.name == raw } ?: ON_DUTY
    }
}

@Keep
@IgnoreExtraProperties
data class AdminStaff(
    @DocumentId val id: String = "",
    val userId: String = "",
    val staffName: String = "",
    val companyId: String = "",
    val role: String = "ADMIN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DutyLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val staffName: String = "",
    val companyId: String = "",
    val status: String = DutyStatus.ON_DUTY.name,
    @ServerTimestamp val loginAt: Timestamp? = null,
    val logoutAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PatientAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val patientType: String = PatientType.NORMAL.name,
    val idNumber: String? = null,
    val idPhotoPreview: String? = null,
    val idPhotoName: String? = null,
    val verificationStatus: String = VerificationStatus.NOT_REQUIRED.name,
    val contactNumber: String? = null,
    val notes: String? = null,
    val accountActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QueueTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val patientName: String = "",
    val patientType: String = PatientType.NORMAL.name,
    val serviceId: String = "",
    val serviceName: String = "",
    val serviceCategory: String = ServiceCategory.PEAK_MORNING.name,
    val ticketNumber: String = "",
    val queueOrder: Long = 0L,
    val priorityLevel: String = PriorityLevel.STANDARD.name,
    val status: String = QueueStatus.WAITING.name,
    val assignedCounter: String? = null,
    val appointmentSlot: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceQueueSummary(
    @DocumentId val id: String = "",
    val serviceId: String = "",
    val serviceName: String = "",
    val nowServingNumber: String = "--",
    val nextTicketSeq: Long = 0L,
    val waitingCount: Long = 0L,
    val departmentAvailable: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SystemSettings(
    @DocumentId val id: String = "",
    val peakHoursLabel: String = "8:00 AM - 11:00 AM",
    val priorityLaneEnabled: Boolean = true,
    val walkInOpen: Boolean = true,
    val maxDailyPerService: Long = 150L,
    val appointmentGraceMinutes: Long = 15L,
    val announcementBanner: String = "Welcome! Senior Citizens & PWD receive automatic priority lane assistance.",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class HospitalService(
    val id: String,
    val prefix: String,
    val name: String,
    val schedule: String,
    val description: String,
    val category: ServiceCategory,
    val isEmergency: Boolean = false
)

object HospitalCatalog {
    val services: List<HospitalService> = listOf(
        // 1. Most likely to have long queues at 8-11 AM
        HospitalService(
            id = "pharmacy",
            prefix = "PH",
            name = "Pharmacy",
            schedule = "24/7",
            description = "OPD patients fill prescriptions after consults. Peak queue 8–11 AM.",
            category = ServiceCategory.PEAK_MORNING
        ),
        HospitalService(
            id = "clinical_laboratory",
            prefix = "LAB",
            name = "Clinical Laboratory",
            schedule = "24/7",
            description = "Morning blood draws and fasting tests. Expect longer wait 8–11 AM.",
            category = ServiceCategory.PEAK_MORNING
        ),
        HospitalService(
            id = "opu_psychiatry",
            prefix = "PSY",
            name = "OPU-Psychiatry Consultation",
            schedule = "Mon–Wed & Fri, 8:00 AM – 3:00 PM",
            description = "Core service of the mental health hospital.",
            category = ServiceCategory.PEAK_MORNING
        ),
        HospitalService(
            id = "opu_medical",
            prefix = "MED",
            name = "OPU-Medical Consultation",
            schedule = "Mon–Fri, 8:00 AM – 5:00 PM",
            description = "General outpatient medical checkups and follow-ups.",
            category = ServiceCategory.PEAK_MORNING
        ),
        HospitalService(
            id = "opu_neurology",
            prefix = "NEU",
            name = "OPU-Neurology Consultation",
            schedule = "Mon–Wed & Fri, 8:00 AM – 3:00 PM",
            description = "Outpatient neurology specialist clinic.",
            category = ServiceCategory.PEAK_MORNING
        ),
        HospitalService(
            id = "emergency",
            prefix = "ER",
            name = "Emergency",
            schedule = "24/7",
            description = "Unscheduled urgent arrivals. Triaged immediately.",
            category = ServiceCategory.PEAK_MORNING,
            isEmergency = true
        ),
        HospitalService(
            id = "malasakit_social_service",
            prefix = "MAL",
            name = "Malasakit Center & Medical Social Service",
            schedule = "24/7",
            description = "Medical financial assistance and hospital billing processing.",
            category = ServiceCategory.PEAK_MORNING
        ),

        // 2. Walk-in services (no appointment tag)
        HospitalService(
            id = "physiotherapy",
            prefix = "PHY",
            name = "Physiotherapy Services",
            schedule = "Walk-In",
            description = "Rehabilitation and physical therapy sessions. No appointment tag.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "clinical_nutrition",
            prefix = "NUT",
            name = "Clinical Nutrition Management Services",
            schedule = "Walk-In",
            description = "Dietary assessment and nutrition care planning.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "hiv_sti_counselling",
            prefix = "HIV",
            name = "HIV/STI Counselling",
            schedule = "Walk-In",
            description = "Confidential counselling and testing guidance.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "art_enrollment",
            prefix = "ART",
            name = "Anti-Retroviral Therapy Enrollment",
            schedule = "Walk-In",
            description = "Program enrollment and treatment support.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "sti_screening",
            prefix = "STI",
            name = "STI Counselling, Screening & Management",
            schedule = "Walk-In",
            description = "Confidential STI screening and clinical management.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "viral_hepa",
            prefix = "HEP",
            name = "Viral Hepa Screening and Treatment",
            schedule = "Walk-In",
            description = "Screening, evaluation, and viral hepatitis care.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "hepatitis_bc",
            prefix = "HBC",
            name = "Hepatitis B & C Consultation",
            schedule = "Walk-In",
            description = "Dedicated Hepatitis B and C physician consultation.",
            category = ServiceCategory.WALK_IN
        ),
        HospitalService(
            id = "women_child_protection",
            prefix = "WCP",
            name = "Women and Child Protection Unit",
            schedule = "Tue & Fri only",
            description = "Walk-in supportive protection and medical social care.",
            category = ServiceCategory.WALK_IN
        ),

        // 3. Appointment-based
        HospitalService(
            id = "tb_consultation",
            prefix = "TB",
            name = "TB Consultation",
            schedule = "Appointment-Based",
            description = "Scheduled tuberculosis clinic consultations.",
            category = ServiceCategory.APPOINTMENT
        ),
        HospitalService(
            id = "xray",
            prefix = "XR",
            name = "X-ray",
            schedule = "24/7 (Usually follows consults)",
            description = "Diagnostic imaging following clinic consultation.",
            category = ServiceCategory.APPOINTMENT
        ),
        HospitalService(
            id = "ecg_eeg",
            prefix = "ECG",
            name = "ECG and EEG",
            schedule = "Appointment-Based",
            description = "Heart ECG and brain EEG diagnostic testing.",
            category = ServiceCategory.APPOINTMENT
        ),
        HospitalService(
            id = "ultrasound_2d_echo",
            prefix = "US",
            name = "Ultrasound & 2D Echo",
            schedule = "Ultrasound: Wed & Fri | 2D Echo: Thu & Sat",
            description = "Scheduled ultrasound and cardiac 2D echocardiogram.",
            category = ServiceCategory.APPOINTMENT
        ),
        HospitalService(
            id = "unawa_psychotherapy",
            prefix = "UNA",
            name = "Unawa Psychotherapy, Neuropsych & Psych Assessment",
            schedule = "Appointment-Based",
            description = "Unawa Psychotherapy Clinic, Neuropsychological Testing & Psychological Assessment.",
            category = ServiceCategory.APPOINTMENT
        ),
        HospitalService(
            id = "dental_services",
            prefix = "DEN",
            name = "Dental Services",
            schedule = "Appointment-Based",
            description = "Tooth extraction, oral prophylaxis, and dental X-ray.",
            category = ServiceCategory.APPOINTMENT
        )
    )

    fun findById(id: String): HospitalService? = services.firstOrNull { it.id == id }
}

data class IdValidationResult(
    val isValid: Boolean,
    val message: String
)

object IdFormatValidator {
    // Accepts Philippine NCDA / OSCA standard dashed formats AND clean test formats (min 8 chars, alphanumeric + dashes)
    private val PWD_REGEX = Regex("^(PWD-[A-Z0-9]{4,}(-[A-Z0-9]{2,})*|[0-9]{2}-[0-9]{4}-[0-9]{3}-[0-9]{4,7})$")
    private val SENIOR_REGEX = Regex("^((SC|OSCA)-[A-Z0-9]{4,}(-[A-Z0-9]{2,})*|[0-9]{2,4}-[0-9]{4,8}(-[0-9]{2,6})*)$")

    fun validate(patientType: PatientType, rawInput: String): IdValidationResult {
        val cleaned = rawInput.trim().uppercase()
        return when (patientType) {
            PatientType.NORMAL -> IdValidationResult(true, "No ID number needed for Normal Patient.")
            PatientType.PWD -> {
                if (cleaned.isEmpty()) {
                    IdValidationResult(false, "Please enter your PWD ID number.")
                } else if (PWD_REGEX.matches(cleaned)) {
                    IdValidationResult(true, "Valid PWD ID format verified.")
                } else {
                    IdValidationResult(
                        false,
                        "Use format PWD-2026-001234 or 13-7404-001-0001234 (uppercase letters/digits with dashes)."
                    )
                }
            }
            PatientType.SENIOR_CITIZEN -> {
                if (cleaned.isEmpty()) {
                    IdValidationResult(false, "Please enter your Senior Citizen / OSCA ID number.")
                } else if (SENIOR_REGEX.matches(cleaned)) {
                    IdValidationResult(true, "Valid Senior Citizen ID format verified.")
                } else {
                    IdValidationResult(
                        false,
                        "Use format SC-2026-001234, OSCA-123456, or 13-2026-001234."
                    )
                }
            }
        }
    }

    fun sampleIdFor(patientType: PatientType): String = when (patientType) {
        PatientType.PWD -> "PWD-2026-001234"
        PatientType.SENIOR_CITIZEN -> "SC-2026-001234"
        PatientType.NORMAL -> ""
    }
}
