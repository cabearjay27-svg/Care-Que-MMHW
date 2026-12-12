package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.data.CareQueueRepository
import com.example.data.CreatedPatientAccount
import com.example.data.LocalAccountStore
import com.example.model.EntryChoice
import com.example.ui.admin.AdminPanelScreen
import com.example.ui.auth.AdminLoginScreen
import com.example.ui.auth.CreateAccountChoiceScreen
import com.example.ui.auth.CreateAdminAccountScreen
import com.example.ui.auth.CreatePatientAccountScreen
import com.example.ui.auth.LoginHubScreen
import com.example.ui.auth.PatientLoginScreen
import com.example.ui.patient.PatientPanelScreen
import com.example.ui.theme.CareQueueTheme
import com.example.viewmodel.ActiveDestination
import com.example.viewmodel.CareQueueViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class RootScreen {
    LOGIN_HUB,
    CREATE_ACCOUNT_CHOICE,
    CREATE_ADMIN_ACCOUNT,
    CREATE_PATIENT_ACCOUNT,
    ADMIN_LOGIN,
    PATIENT_LOGIN,
    PORTAL_ACTIVE
}

private data class PendingPortalSession(
    val choice: EntryChoice,
    val adminStaffName: String? = null,
    val adminCompanyId: String? = null,
    val patientAccountToSync: CreatedPatientAccount? = null
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CareQueueTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val accountStore = remember { LocalAccountStore(context) }

    var rootScreen by remember { mutableStateOf(RootScreen.LOGIN_HUB) }
    var hubBanner by remember { mutableStateOf<String?>(null) }
    var pendingSession by remember { mutableStateOf<PendingPortalSession?>(null) }

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val activeUser = currentUser
    val session = pendingSession
    if (rootScreen == RootScreen.PORTAL_ACTIVE && activeUser != null && session != null) {
        key(activeUser.uid, session) {
            AuthenticatedPortalRoot(
                user = activeUser,
                session = session,
                accountStore = accountStore,
                onExitToLoginHub = { message ->
                    pendingSession = null
                    hubBanner = message
                    rootScreen = RootScreen.LOGIN_HUB
                }
            )
        }
        return
    }

    when (rootScreen) {
        RootScreen.LOGIN_HUB, RootScreen.PORTAL_ACTIVE -> {
            LoginHubScreen(
                signedInEmail = activeUser?.email,
                statusBanner = hubBanner,
                onDismissBanner = { hubBanner = null },
                onSelectAdminLogin = {
                    hubBanner = null
                    rootScreen = RootScreen.ADMIN_LOGIN
                },
                onSelectPatientLogin = {
                    hubBanner = null
                    rootScreen = RootScreen.PATIENT_LOGIN
                },
                onSelectCreateAccount = {
                    hubBanner = null
                    rootScreen = RootScreen.CREATE_ACCOUNT_CHOICE
                },
                onSignOutGoogle = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = {
                            hubBanner = "Signed out of Google."
                        }
                    )
                }
            )
        }

        RootScreen.CREATE_ACCOUNT_CHOICE -> {
            CreateAccountChoiceScreen(
                onBack = { rootScreen = RootScreen.LOGIN_HUB },
                onChooseCreateAdmin = { rootScreen = RootScreen.CREATE_ADMIN_ACCOUNT },
                onChooseCreatePatient = { rootScreen = RootScreen.CREATE_PATIENT_ACCOUNT }
            )
        }

        RootScreen.CREATE_ADMIN_ACCOUNT -> {
            CreateAdminAccountScreen(
                accountStore = accountStore,
                onBack = { rootScreen = RootScreen.CREATE_ACCOUNT_CHOICE },
                onAccountCreated = { created ->
                    hubBanner = "Admin account created for ${created.staffName} (${created.companyId}). You can now log in using Admin Login."
                    rootScreen = RootScreen.LOGIN_HUB
                }
            )
        }

        RootScreen.CREATE_PATIENT_ACCOUNT -> {
            CreatePatientAccountScreen(
                accountStore = accountStore,
                onBack = { rootScreen = RootScreen.CREATE_ACCOUNT_CHOICE },
                onAccountCreated = { created ->
                    hubBanner = "Patient account created for ${created.fullName} (@${created.username}). You can now log in using Patient Login."
                    rootScreen = RootScreen.LOGIN_HUB
                }
            )
        }

        RootScreen.ADMIN_LOGIN -> {
            AdminLoginScreen(
                accountStore = accountStore,
                onBack = { rootScreen = RootScreen.LOGIN_HUB },
                onAdminAuthenticated = { staffName, companyId ->
                    pendingSession = PendingPortalSession(
                        choice = EntryChoice.ADMIN_LOGIN,
                        adminStaffName = staffName,
                        adminCompanyId = companyId
                    )
                    rootScreen = RootScreen.PORTAL_ACTIVE
                }
            )
        }

        RootScreen.PATIENT_LOGIN -> {
            PatientLoginScreen(
                accountStore = accountStore,
                onBack = { rootScreen = RootScreen.LOGIN_HUB },
                onPatientAuthenticated = { createdPatient ->
                    pendingSession = PendingPortalSession(
                        choice = EntryChoice.PATIENT_LOGIN,
                        patientAccountToSync = createdPatient
                    )
                    rootScreen = RootScreen.PORTAL_ACTIVE
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedPortalRoot(
    user: FirebaseUser,
    session: PendingPortalSession,
    accountStore: LocalAccountStore,
    onExitToLoginHub: (String?) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: CareQueueViewModel = viewModel(
        key = "${user.uid}_${session.choice.name}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CareQueueViewModel(
                    repository = CareQueueRepository(db),
                    currentUserId = user.uid,
                    initialChoice = session.choice
                )
            }
        }
    )

    LaunchedEffect(session) {
        if (session.choice == EntryChoice.ADMIN_LOGIN &&
            !session.adminStaffName.isNullOrBlank() &&
            !session.adminCompanyId.isNullOrBlank()
        ) {
            viewModel.verifyAndEnterAdmin(session.adminStaffName, session.adminCompanyId)
        } else if (session.choice == EntryChoice.PATIENT_LOGIN) {
            val toSync = session.patientAccountToSync
            if (toSync != null) {
                viewModel.savePatientAccount(
                    fullName = toSync.fullName,
                    patientType = toSync.patientType,
                    idNumber = toSync.idNumber,
                    idPhotoPreview = toSync.idPhotoPreview,
                    idPhotoName = toSync.idPhotoName,
                    contactNumber = toSync.contactNumber
                )
            } else {
                viewModel.navigateTo(ActiveDestination.PATIENT_PANEL)
            }
        }
    }

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val activeAdmin by viewModel.activeAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val profileState by viewModel.patientProfileState.collectAsStateWithLifecycle()
    val myTicketsState by viewModel.myTicketsState.collectAsStateWithLifecycle()
    val summariesState by viewModel.serviceSummariesState.collectAsStateWithLifecycle()
    val settingsState by viewModel.systemSettingsState.collectAsStateWithLifecycle()
    val allQueuesState by viewModel.allQueuesState.collectAsStateWithLifecycle()
    val allPatientsState by viewModel.allPatientsState.collectAsStateWithLifecycle()
    val dutyLogsState by viewModel.dutyLogsState.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 700.dp

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { _ ->
            when (destination) {
                ActiveDestination.CREATE_ACCOUNT -> {
                    val profile = (profileState as? UiState.Success)?.data
                    CreatePatientAccountScreen(
                        accountStore = accountStore,
                        existingProfile = profile,
                        submitButtonLabel = "Save Profile & Return to Patient Panel",
                        onBack = { viewModel.navigateTo(ActiveDestination.PATIENT_PANEL) },
                        onAccountCreated = { updated ->
                            viewModel.savePatientAccount(
                                fullName = updated.fullName,
                                patientType = updated.patientType,
                                idNumber = updated.idNumber,
                                idPhotoPreview = updated.idPhotoPreview,
                                idPhotoName = updated.idPhotoName,
                                contactNumber = updated.contactNumber
                            )
                        }
                    )
                }

                ActiveDestination.ADMIN_PANEL -> {
                    AdminPanelScreen(
                        isWideScreen = isWideScreen,
                        activeAdmin = activeAdmin,
                        allQueuesState = allQueuesState,
                        summariesState = summariesState,
                        allPatientsState = allPatientsState,
                        dutyLogsState = dutyLogsState,
                        settingsState = settingsState,
                        isBusy = isBusy,
                        onUpdateQueue = { ticket, status, priority, order, counter, notes ->
                            viewModel.adminUpdateQueue(ticket, status, priority, order, counter, notes)
                        },
                        onCreateTestTicket = { name, type, service, notes ->
                            viewModel.adminCreateTestTicket(name, type, service, notes)
                        },
                        onSetDepartmentAvailability = { service, available ->
                            viewModel.adminSetDepartmentAvailable(service, available)
                        },
                        onUpdatePatient = { patient, type, verification, active, notes ->
                            viewModel.adminUpdatePatient(patient, type, verification, active, notes)
                        },
                        onSaveSettings = { peak, priority, walkIn, maxDaily, grace, banner ->
                            viewModel.adminSaveSystemSettings(peak, priority, walkIn, maxDaily, grace, banner)
                        },
                        onEndDutyAndExit = {
                            viewModel.exitAdminToPortalHub {
                                onExitToLoginHub("Admin duty shift ended and logout time recorded.")
                            }
                        }
                    )
                }

                else -> {
                    PatientPanelScreen(
                        isWideScreen = isWideScreen,
                        defaultDisplayName = user.displayName.orEmpty(),
                        userId = user.uid,
                        profileState = profileState,
                        ticketsState = myTicketsState,
                        summariesState = summariesState,
                        settingsState = settingsState,
                        isBusy = isBusy,
                        onEditRegistration = { viewModel.navigateTo(ActiveDestination.CREATE_ACCOUNT) },
                        onJoinQueue = { service, account, slot, notes, priorityEnabled ->
                            viewModel.joinQueue(service, account, slot, notes, priorityEnabled)
                        },
                        onCancelTicket = { ticket -> viewModel.cancelOwnTicket(ticket) },
                        onBackToPortalHub = { onExitToLoginHub(null) }
                    )
                }
            }
        }
    }
}
