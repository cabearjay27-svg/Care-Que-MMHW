package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AccessTimeFilled
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.decodeIdPreviewBitmap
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
import com.example.ui.theme.SkyBlueCanvas
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    isWideScreen: Boolean,
    activeAdmin: AdminStaff?,
    allQueuesState: UiState<List<QueueTicket>>,
    summariesState: UiState<List<ServiceQueueSummary>>,
    allPatientsState: UiState<List<PatientAccount>>,
    dutyLogsState: UiState<List<DutyLog>>,
    settingsState: UiState<SystemSettings>,
    isBusy: Boolean,
    onUpdateQueue: (QueueTicket, QueueStatus, PriorityLevel, Long, String?, String?) -> Unit,
    onCreateTestTicket: (String, PatientType, HospitalService, String?) -> Unit,
    onSetDepartmentAvailability: (HospitalService, Boolean) -> Unit,
    onUpdatePatient: (PatientAccount, PatientType, VerificationStatus, Boolean, String?) -> Unit,
    onSaveSettings: (String, Boolean, Boolean, Long, Long, String) -> Unit,
    onEndDutyAndExit: () -> Unit
) {
    BackHandler(onBack = onEndDutyAndExit)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showHistoryMode by remember { mutableStateOf(false) }
    var editingTicket by remember { mutableStateOf<QueueTicket?>(null) }
    var showAddTestTicketDialog by remember { mutableStateOf(false) }
    var editingPatient by remember { mutableStateOf<PatientAccount?>(null) }

    val queues = (allQueuesState as? UiState.Success)?.data.orEmpty()
    val patients = (allPatientsState as? UiState.Success)?.data.orEmpty()
    val dutyLogs = (dutyLogsState as? UiState.Success)?.data.orEmpty()
    val settings = (settingsState as? UiState.Success)?.data ?: SystemSettings()

    SkyBlueCanvas {
        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                ) {
                    Spacer(Modifier.height(12.dp))
                    NavigationRailItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = "Queues") },
                        label = { Text("Queues") }
                    )
                    NavigationRailItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Filled.LocalHospital, contentDescription = "Departments") },
                        label = { Text("Depts") }
                    )
                    NavigationRailItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Filled.People, contentDescription = "Users") },
                        label = { Text("Users") }
                    )
                    NavigationRailItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Filled.AccessTimeFilled, contentDescription = "On Duty") },
                        label = { Text("On Duty") }
                    )
                    NavigationRailItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                        label = { Text("Settings") }
                    )
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ),
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.admin_panel_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "On Duty: ${activeAdmin?.staffName ?: "Staff"} (${activeAdmin?.companyId ?: "--"})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = onEndDutyAndExit,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_end_duty_logout")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "End Duty & Log Out")
                                Spacer(Modifier.width(4.dp))
                                Text("End Duty")
                            }
                        }
                    )
                },
                floatingActionButton = {
                    if (selectedTab == 0 && !showHistoryMode) {
                        FloatingActionButton(
                            onClick = { showAddTestTicketDialog = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("admin_add_test_ticket_fab")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Walk-In Test Ticket")
                        }
                    }
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = "Queues") },
                                label = { Text("Queues") },
                                modifier = Modifier.testTag("admin_tab_queues")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Filled.LocalHospital, contentDescription = "Departments") },
                                label = { Text("Depts") },
                                modifier = Modifier.testTag("admin_tab_departments")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Filled.People, contentDescription = "Users") },
                                label = { Text("Users") },
                                modifier = Modifier.testTag("admin_tab_users")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Filled.AccessTimeFilled, contentDescription = "On Duty") },
                                label = { Text("On Duty") },
                                modifier = Modifier.testTag("admin_tab_duty")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 4,
                                onClick = { selectedTab = 4 },
                                icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") },
                                modifier = Modifier.testTag("admin_tab_settings")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (selectedTab) {
                        0 -> Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SingleChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .widthIn(max = 820.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                SegmentedButton(
                                    selected = !showHistoryMode,
                                    onClick = { showHistoryMode = false },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    icon = {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ViewList,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_queue_mode_live")
                                ) {
                                    Text("Live Queues")
                                }
                                SegmentedButton(
                                    selected = showHistoryMode,
                                    onClick = { showHistoryMode = true },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    icon = {
                                        Icon(
                                            Icons.Filled.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("admin_queue_mode_history")
                                ) {
                                    Text("Patient History")
                                }
                            }
                            if (showHistoryMode) {
                                AdminPatientHistoryTab(queues = queues)
                            } else {
                                AdminQueuesTab(
                                    queues = queues,
                                    onCallServe = { ticket ->
                                        onUpdateQueue(
                                            ticket,
                                            QueueStatus.SERVING,
                                            PriorityLevel.fromRaw(ticket.priorityLevel),
                                            ticket.queueOrder,
                                            ticket.assignedCounter ?: "Window 1",
                                            ticket.notes
                                        )
                                    },
                                    onComplete = { ticket ->
                                        onUpdateQueue(
                                            ticket,
                                            QueueStatus.COMPLETED,
                                            PriorityLevel.fromRaw(ticket.priorityLevel),
                                            ticket.queueOrder,
                                            ticket.assignedCounter,
                                            ticket.notes
                                        )
                                    },
                                    onEditTicket = { editingTicket = it }
                                )
                            }
                        }
                        1 -> AdminDepartmentsTab(
                            summariesState = summariesState,
                            isBusy = isBusy,
                            onSetDepartmentAvailability = onSetDepartmentAvailability
                        )
                        2 -> AdminManageUsersTab(
                            patients = patients,
                            onEditUser = { editingPatient = it }
                        )
                        3 -> AdminDutyLogsTab(dutyLogs = dutyLogs)
                        4 -> AdminSystemSettingsTab(
                            settings = settings,
                            isBusy = isBusy,
                            onSave = onSaveSettings
                        )
                    }
                }
            }
        }
    }

    editingTicket?.let { ticket ->
        EditQueueTicketDialog(
            ticket = ticket,
            isBusy = isBusy,
            onDismiss = { editingTicket = null },
            onSave = { status, priority, order, counter, notes ->
                onUpdateQueue(ticket, status, priority, order, counter, notes)
                editingTicket = null
            }
        )
    }

    if (showAddTestTicketDialog) {
        AddTestQueueDialog(
            summariesState = summariesState,
            isBusy = isBusy,
            onDismiss = { showAddTestTicketDialog = false },
            onCreate = { name, type, service, notes ->
                onCreateTestTicket(name, type, service, notes)
                showAddTestTicketDialog = false
            }
        )
    }

    editingPatient?.let { patient ->
        EditPatientUserDialog(
            patient = patient,
            isBusy = isBusy,
            onDismiss = { editingPatient = null },
            onSave = { type, verification, active, notes ->
                onUpdatePatient(patient, type, verification, active, notes)
                editingPatient = null
            }
        )
    }
}

@Composable
private fun AdminQueuesTab(
    queues: List<QueueTicket>,
    onCallServe: (QueueTicket) -> Unit,
    onComplete: (QueueTicket) -> Unit,
    onEditTicket: (QueueTicket) -> Unit
) {
    var statusFilter by remember { mutableStateOf<QueueStatus?>(null) }

    val waitingCount = queues.count { it.status == QueueStatus.WAITING.name }
    val servingCount = queues.count { it.status == QueueStatus.SERVING.name }
    val completedCount = queues.count { it.status == QueueStatus.COMPLETED.name }

    val filtered = remember(queues, statusFilter) {
        if (statusFilter == null) queues else queues.filter { it.status == statusFilter!!.name }
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 820.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox("Waiting", waitingCount.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricBox("Serving", servingCount.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                MetricBox("Done", completedCount.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("All (${queues.size})") }
                )
                QueueStatus.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(st.label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(24.dp)) {
                        Text("No Queue Tickets Found", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Tap the + button to create a walk-in test ticket or wait for patients to join.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id }) { ticket ->
                val status = QueueStatus.fromRaw(ticket.status)
                val priority = PriorityLevel.fromRaw(ticket.priorityLevel)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ticket.ticketNumber,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "Order #${ticket.queueOrder}",
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                color = when (status) {
                                    QueueStatus.SERVING -> MaterialTheme.colorScheme.secondaryContainer
                                    QueueStatus.WAITING -> MaterialTheme.colorScheme.primaryContainer
                                    QueueStatus.COMPLETED -> MaterialTheme.colorScheme.surfaceVariant
                                    QueueStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "${ticket.patientName} • ${PatientType.fromRaw(ticket.patientType).label}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${ticket.serviceName} (${priority.label})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!ticket.assignedCounter.isNullOrBlank()) {
                            Text(
                                text = "Assigned Counter: ${ticket.assignedCounter}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            if (status == QueueStatus.WAITING) {
                                Button(
                                    onClick = { onCallServe(ticket) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Serve Now")
                                }
                            }
                            if (status == QueueStatus.WAITING || status == QueueStatus.SERVING) {
                                Button(
                                    onClick = { onComplete(ticket) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Complete")
                                }
                            }
                            OutlinedButton(
                                onClick = { onEditTicket(ticket) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_queue_${ticket.id}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit Queue")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = accent)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminManageUsersTab(
    patients: List<PatientAccount>,
    onEditUser: (PatientAccount) -> Unit
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(patients, search) {
        val q = search.trim()
        if (q.isEmpty()) patients else patients.filter {
            it.fullName.contains(q, ignoreCase = true) ||
                it.idNumber.orEmpty().contains(q, ignoreCase = true) ||
                it.patientType.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 820.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search users by name, PWD/Senior ID, or type") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_user_search")
            )
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No registered patient accounts yet.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { patient ->
                val type = PatientType.fromRaw(patient.patientType)
                val verification = VerificationStatus.fromRaw(patient.verificationStatus)
                val idBitmap = remember(patient.idPhotoPreview) { decodeIdPreviewBitmap(patient.idPhotoPreview) }

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(patient.fullName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${type.label} • ${if (patient.accountActive) "Active" else "Inactive"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                color = if (verification == VerificationStatus.VERIFIED) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = verification.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (!patient.idNumber.isNullOrBlank()) {
                            Text(
                                text = "ID Number: ${patient.idNumber}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (idBitmap != null) {
                            Image(
                                bitmap = idBitmap.asImageBitmap(),
                                contentDescription = "Uploaded verification ID card",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }

                        Button(
                            onClick = { onEditUser(patient) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("manage_user_${patient.id}")
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify ID / Manage User")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPatientHistoryTab(queues: List<QueueTicket>) {
    var query by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("MMM dd, yyyy h:mm a", Locale.getDefault()) }
    val matches = remember(queues, query) {
        val q = query.trim()
        if (q.isEmpty()) queues else queues.filter {
            it.patientName.contains(q, ignoreCase = true) ||
                it.ticketNumber.contains(q, ignoreCase = true) ||
                it.serviceName.contains(q, ignoreCase = true) ||
                it.userId.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 820.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search Patient History") },
                placeholder = { Text("Name, ticket (e.g. PH-001), or service") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_history_search")
            )
        }

        items(matches, key = { "hist_${it.id}" }) { ticket ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${ticket.ticketNumber} • ${ticket.patientName}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = QueueStatus.fromRaw(ticket.status).label,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(ticket.serviceName, style = MaterialTheme.typography.bodyMedium)
                    val ts = ticket.createdAt?.toDate()?.let { formatter.format(it) } ?: "Pending timestamp"
                    Text(
                        text = "$ts • ${PatientType.fromRaw(ticket.patientType).label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminDutyLogsTab(dutyLogs: List<DutyLog>) {
    val formatter = remember { SimpleDateFormat("MMM dd, yyyy h:mm:ss a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.widthIn(max = 820.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Staff Duty Logs are tamper-locked. Names, Company IDs, and Login/Logout timestamps are automatically recorded and cannot be edited.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        items(dutyLogs, key = { it.id }) { log ->
            val onDuty = log.status == DutyStatus.ON_DUTY.name
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = if (onDuty) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = log.staffName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Surface(
                            color = if (onDuty) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = DutyStatus.fromRaw(log.status).label,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "Company ID: ${log.companyId}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val loginText = log.loginAt?.toDate()?.let { formatter.format(it) } ?: "Recording..."
                    val logoutText = log.logoutAt?.toDate()?.let { formatter.format(it) } ?: "Still On Duty"
                    Text("Logged In: $loginText", style = MaterialTheme.typography.bodyMedium)
                    Text("Logged Out: $logoutText", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun AdminSystemSettingsTab(
    settings: SystemSettings,
    isBusy: Boolean,
    onSave: (String, Boolean, Boolean, Long, Long, String) -> Unit
) {
    var peakLabel by remember(settings) { mutableStateOf(settings.peakHoursLabel) }
    var priorityLane by remember(settings) { mutableStateOf(settings.priorityLaneEnabled) }
    var walkInOpen by remember(settings) { mutableStateOf(settings.walkInOpen) }
    var maxDaily by remember(settings) { mutableStateOf(settings.maxDailyPerService.toString()) }
    var graceMins by remember(settings) { mutableStateOf(settings.appointmentGraceMinutes.toString()) }
    var banner by remember(settings) { mutableStateOf(settings.announcementBanner) }

    LazyColumn(
        modifier = Modifier.widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Hospital Queue Settings", style = MaterialTheme.typography.titleLarge)

                    OutlinedTextField(
                        value = peakLabel,
                        onValueChange = { peakLabel = it },
                        label = { Text("Peak Morning Hours Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("PWD & Senior Priority Lane", style = MaterialTheme.typography.titleMedium)
                            Text("Automatically prioritize PWD and Senior Citizens", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = priorityLane, onCheckedChange = { priorityLane = it })
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Walk-In Services Open", style = MaterialTheme.typography.titleMedium)
                            Text("Allow patients to join Walk-In queues", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(checked = walkInOpen, onCheckedChange = { walkInOpen = it })
                    }

                    OutlinedTextField(
                        value = maxDaily,
                        onValueChange = { maxDaily = it.filter(Char::isDigit) },
                        label = { Text("Max Daily Tickets per Service") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = graceMins,
                        onValueChange = { graceMins = it.filter(Char::isDigit) },
                        label = { Text("Appointment Grace Period (Minutes)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = banner,
                        onValueChange = { banner = it },
                        label = { Text("Patient Announcement Banner") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSave(
                                peakLabel,
                                priorityLane,
                                walkInOpen,
                                maxDaily.toLongOrNull() ?: 150L,
                                graceMins.toLongOrNull() ?: 15L,
                                banner
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("admin_save_settings_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Update System Settings")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditQueueTicketDialog(
    ticket: QueueTicket,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (QueueStatus, PriorityLevel, Long, String?, String?) -> Unit
) {
    var status by remember { mutableStateOf(QueueStatus.fromRaw(ticket.status)) }
    var priority by remember { mutableStateOf(PriorityLevel.fromRaw(ticket.priorityLevel)) }
    var orderText by remember { mutableStateOf(ticket.queueOrder.toString()) }
    var counter by remember { mutableStateOf(ticket.assignedCounter.orEmpty()) }
    var notes by remember { mutableStateOf(ticket.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Queue ${ticket.ticketNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${ticket.patientName} • ${ticket.serviceName}", style = MaterialTheme.typography.titleMedium)

                Text("Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QueueStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }

                Text("Priority Tier", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PriorityLevel.entries.forEach { pr ->
                        FilterChip(
                            selected = priority == pr,
                            onClick = { priority = pr },
                            label = { Text(pr.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = orderText,
                    onValueChange = { orderText = it.filter(Char::isDigit) },
                    label = { Text("Queue Order Number (Lower = Earlier)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = counter,
                    onValueChange = { counter = it },
                    label = { Text("Assigned Counter / Room") },
                    placeholder = { Text("e.g. Window 2 / Room 104") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Staff Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        status,
                        priority,
                        orderText.toLongOrNull() ?: ticket.queueOrder,
                        counter.takeIf { it.isNotBlank() },
                        notes.takeIf { it.isNotBlank() }
                    )
                },
                enabled = !isBusy
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddTestQueueDialog(
    summariesState: UiState<List<ServiceQueueSummary>>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, PatientType, HospitalService, String?) -> Unit
) {
    val summariesMap = remember(summariesState) {
        (summariesState as? UiState.Success)?.data.orEmpty().associateBy { it.serviceId.ifBlank { it.id } }
    }
    var patientName by remember { mutableStateOf("Juan Dela Cruz") }
    var patientType by remember { mutableStateOf(PatientType.SENIOR_CITIZEN) }
    var selectedService by remember {
        mutableStateOf(
            HospitalCatalog.services.firstOrNull { summariesMap[it.id]?.departmentAvailable != false }
                ?: HospitalCatalog.services.first()
        )
    }
    var expanded by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    val selectedAvailable = summariesMap[selectedService.id]?.departmentAvailable != false

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Walk-In Test Queue Ticket") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = patientName,
                    onValueChange = { patientName = it },
                    label = { Text("Patient Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PatientType.entries.forEach { t ->
                        FilterChip(
                            selected = patientType == t,
                            onClick = { patientType = t },
                            label = { Text(t.shortBadge) }
                        )
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = if (selectedAvailable) selectedService.name else "${selectedService.name} (Not Available)",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Hospital Service") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        HospitalCatalog.services.forEach { svc ->
                            val svcAvailable = summariesMap[svc.id]?.departmentAvailable != false
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (svcAvailable) {
                                            "${svc.name} (${svc.category.queueTag})"
                                        } else {
                                            "${svc.name} (Disabled / Not Available)"
                                        }
                                    )
                                },
                                onClick = {
                                    selectedService = svc
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                if (!selectedAvailable) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "This department is disabled and unavailable for all patients, including PWD and Senior Citizens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(patientName, patientType, selectedService, notes.takeIf { it.isNotBlank() }) },
                enabled = !isBusy && selectedAvailable && patientName.trim().length >= 2
            ) {
                Text("Issue Ticket")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EditPatientUserDialog(
    patient: PatientAccount,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (PatientType, VerificationStatus, Boolean, String?) -> Unit
) {
    var type by remember { mutableStateOf(PatientType.fromRaw(patient.patientType)) }
    var verification by remember { mutableStateOf(VerificationStatus.fromRaw(patient.verificationStatus)) }
    var active by remember { mutableStateOf(patient.accountActive) }
    var notes by remember { mutableStateOf(patient.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage: ${patient.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Patient Type", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PatientType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.shortBadge) }
                        )
                    }
                }

                Text("ID Verification Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VerificationStatus.entries.forEach { v ->
                        FilterChip(
                            selected = verification == v,
                            onClick = { verification = v },
                            label = { Text(v.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Account Active", style = MaterialTheme.typography.titleMedium)
                    Switch(checked = active, onCheckedChange = { active = it })
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Admin Verification Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(type, verification, active, notes.takeIf { it.isNotBlank() }) },
                enabled = !isBusy
            ) {
                Text("Save User")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
