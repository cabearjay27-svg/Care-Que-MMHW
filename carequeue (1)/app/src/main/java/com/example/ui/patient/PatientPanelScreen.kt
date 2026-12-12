package com.example.ui.patient

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AccessibleForward
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Elderly
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.decodeIdPreviewBitmap
import com.example.model.HospitalCatalog
import com.example.model.HospitalService
import com.example.model.PatientAccount
import com.example.model.PatientType
import com.example.model.PriorityLevel
import com.example.model.QueueStatus
import com.example.model.QueueTicket
import com.example.model.ServiceCategory
import com.example.model.ServiceQueueSummary
import com.example.model.SystemSettings
import com.example.model.VerificationStatus
import com.example.ui.theme.SkyBlueCanvas
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatientPanelScreen(
    isWideScreen: Boolean,
    defaultDisplayName: String,
    userId: String,
    profileState: UiState<PatientAccount?>,
    ticketsState: UiState<List<QueueTicket>>,
    summariesState: UiState<List<ServiceQueueSummary>>,
    settingsState: UiState<SystemSettings>,
    isBusy: Boolean,
    onEditRegistration: () -> Unit,
    onJoinQueue: (HospitalService, PatientAccount, String?, String?, Boolean) -> Unit,
    onCancelTicket: (QueueTicket) -> Unit,
    onBackToPortalHub: () -> Unit
) {
    BackHandler(onBack = onBackToPortalHub)

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ServiceCategory?>(null) }
    var servicePendingJoin by remember { mutableStateOf<HospitalService?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val effectiveAccount = profile ?: PatientAccount(
        userId = userId,
        fullName = defaultDisplayName.ifBlank { "Patient" },
        patientType = PatientType.NORMAL.name
    )
    val settings = (settingsState as? UiState.Success)?.data ?: SystemSettings()
    val tickets = (ticketsState as? UiState.Success)?.data.orEmpty()
    val summariesMap = ((summariesState as? UiState.Success)?.data.orEmpty())
        .associateBy { it.serviceId.ifBlank { it.id } }
    val activeTickets = tickets.filter {
        it.status == QueueStatus.WAITING.name || it.status == QueueStatus.SERVING.name
    }

    SkyBlueCanvas {
        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                ) {
                    Spacer(Modifier.height(16.dp))
                    NavigationRailItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Filled.MedicalServices, contentDescription = "Services") },
                        label = { Text("Services") }
                    )
                    NavigationRailItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Filled.History, contentDescription = "My Tickets") },
                        label = { Text("My Tickets") }
                    )
                    NavigationRailItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Filled.Badge, contentDescription = "My ID") },
                        label = { Text("My ID") }
                    )
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        ),
                        title = {
                            Column {
                                Text(
                                    text = stringResource(R.string.patient_panel_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Hello, ${effectiveAccount.fullName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        actions = {
                            TextButton(
                                onClick = onBackToPortalHub,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("patient_switch_portal_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Menu")
                            }
                        }
                    )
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
                                icon = { Icon(Icons.Filled.MedicalServices, contentDescription = "Services") },
                                label = { Text("Services") },
                                modifier = Modifier.testTag("patient_tab_services")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Filled.History, contentDescription = "My Tickets") },
                                label = { Text("My Tickets") },
                                modifier = Modifier.testTag("patient_tab_tickets")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Filled.Badge, contentDescription = "My ID") },
                                label = { Text("My ID") },
                                modifier = Modifier.testTag("patient_tab_profile")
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
                        0 -> ServicesBrowserContent(
                            profile = profile,
                            patientType = PatientType.fromRaw(effectiveAccount.patientType),
                            settings = settings,
                            activeTickets = activeTickets,
                            summariesMap = summariesMap,
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            selectedCategory = selectedCategory,
                            onSelectCategory = { selectedCategory = it },
                            onEditRegistration = onEditRegistration,
                            onSelectService = { servicePendingJoin = it },
                            onCancelTicket = onCancelTicket
                        )
                        1 -> PatientTicketHistoryContent(
                            tickets = tickets,
                            onCancelTicket = onCancelTicket
                        )
                        2 -> PatientProfileContent(
                            profile = profile,
                            fallbackName = effectiveAccount.fullName,
                            onEditRegistration = onEditRegistration
                        )
                    }
                }
            }
        }
    }

    servicePendingJoin?.let { service ->
        val stillAvailable = summariesMap[service.id]?.departmentAvailable != false
        JoinQueueDialog(
            service = service,
            account = effectiveAccount,
            settings = settings,
            departmentAvailable = stillAvailable,
            isBusy = isBusy,
            onDismiss = { servicePendingJoin = null },
            onConfirm = { slot, notes ->
                onJoinQueue(service, effectiveAccount, slot, notes, settings.priorityLaneEnabled)
                servicePendingJoin = null
            }
        )
    }
}

@Composable
private fun ServicesBrowserContent(
    profile: PatientAccount?,
    patientType: PatientType,
    settings: SystemSettings,
    activeTickets: List<QueueTicket>,
    summariesMap: Map<String, ServiceQueueSummary>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: ServiceCategory?,
    onSelectCategory: (ServiceCategory?) -> Unit,
    onEditRegistration: () -> Unit,
    onSelectService: (HospitalService) -> Unit,
    onCancelTicket: (QueueTicket) -> Unit
) {
    val filteredServices = remember(searchQuery, selectedCategory) {
        HospitalCatalog.services.filter { svc ->
            val matchesCat = selectedCategory == null || svc.category == selectedCategory
            val q = searchQuery.trim()
            val matchesSearch = q.isEmpty() ||
                svc.name.contains(q, ignoreCase = true) ||
                svc.description.contains(q, ignoreCase = true) ||
                svc.schedule.contains(q, ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    val grouped = remember(filteredServices) {
        ServiceCategory.entries.mapNotNull { cat ->
            val items = filteredServices.filter { it.category == cat }
            if (items.isEmpty()) null else cat to items
        }
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (settings.announcementBanner.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Campaign,
                            contentDescription = "Announcement",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = settings.announcementBanner,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        val unavailableDepts = HospitalCatalog.services.filter {
            summariesMap[it.id]?.departmentAvailable == false
        }
        if (unavailableDepts.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("patient_unavailable_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Filled.Block,
                            contentDescription = "Unavailable departments",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Currently Unavailable (${unavailableDepts.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "${unavailableDepts.joinToString(", ") { it.name }} — Not available for Regular, PWD, or Senior Citizen queues.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        }

        if (profile == null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Are you a Senior Citizen or PWD?",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = "Register your Senior or PWD ID card to receive Priority Lane assistance automatically.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Button(
                            onClick = onEditRegistration,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("prompt_create_account_button")
                        ) {
                            Text("Register Senior / PWD / Patient ID")
                        }
                    }
                }
            }
        }

        if (activeTickets.isNotEmpty()) {
            item {
                Text(
                    text = "Your Active Queue Ticket",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            items(activeTickets, key = { "active_${it.id}" }) { ticket ->
                ActiveTicketHeroCard(
                    ticket = ticket,
                    summary = summariesMap[ticket.serviceId],
                    onCancel = { onCancelTicket(ticket) }
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search hospital service (e.g. Pharmacy, X-ray)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("patient_service_search")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All Services (${HospitalCatalog.services.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
                ServiceCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) },
                        label = { Text(cat.queueTag) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
        }

        grouped.forEach { (category, services) ->
            item(key = "header_${category.name}") {
                CategorySectionBanner(category = category, settings = settings)
            }
            items(services, key = { it.id }) { service ->
                val summary = summariesMap[service.id]
                val deptAvailable = summary?.departmentAvailable != false
                val walkInBlocked = category == ServiceCategory.WALK_IN && !settings.walkInOpen
                ServiceQueueCard(
                    service = service,
                    summary = summary,
                    patientType = patientType,
                    departmentAvailable = deptAvailable,
                    walkInClosed = walkInBlocked,
                    onGetTicket = { onSelectService(service) }
                )
            }
        }
    }
}

@Composable
private fun ActiveTicketHeroCard(
    ticket: QueueTicket,
    summary: ServiceQueueSummary?,
    onCancel: () -> Unit
) {
    val isServing = ticket.status == QueueStatus.SERVING.name
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isServing) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            2.dp,
            if (isServing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isServing) "IT IS YOUR TURN NOW!" else "YOUR QUEUE NUMBER",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isServing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = ticket.ticketNumber,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = if (isServing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = QueueStatus.fromRaw(ticket.status).label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isServing) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = ticket.serviceName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Now Serving: ${summary?.nowServingNumber ?: "--"}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!ticket.assignedCounter.isNullOrBlank()) {
                    Text(
                        text = "• Counter: ${ticket.assignedCounter}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (ticket.priorityLevel == PriorityLevel.PRIORITY_PWD_SENIOR.name) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Priority Lane: ${PatientType.fromRaw(ticket.patientType).shortBadge}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (ticket.status == QueueStatus.WAITING.name) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cancel_ticket_${ticket.id}")
                ) {
                    Text("Cancel This Ticket")
                }
            }
        }
    }
}

@Composable
private fun CategorySectionBanner(
    category: ServiceCategory,
    settings: SystemSettings
) {
    val (bg, tint, icon) = when (category) {
        ServiceCategory.PEAK_MORNING -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Filled.WarningAmber
        )
        ServiceCategory.WALK_IN -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            Icons.Filled.DirectionsWalk
        )
        ServiceCategory.APPOINTMENT -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Filled.CalendarMonth
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = if (category == ServiceCategory.PEAK_MORNING) {
                        "High Queue (${settings.peakHoursLabel})"
                    } else {
                        category.title
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = tint
                )
                Text(
                    text = category.seniorSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tint
                )
            }
        }
    }
}

@Composable
private fun ServiceQueueCard(
    service: HospitalService,
    summary: ServiceQueueSummary?,
    patientType: PatientType,
    departmentAvailable: Boolean,
    walkInClosed: Boolean,
    onGetTicket: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (departmentAvailable) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
            }
        ),
        border = if (departmentAvailable) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = service.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = service.schedule,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (service.isEmergency) MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = service.prefix,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (service.isEmergency) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        color = if (departmentAvailable) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (departmentAvailable) "Available" else "Unavailable",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (departmentAvailable) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("patient_dept_status_${service.id}")
                        )
                    }
                }
            }

            Text(
                text = service.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!departmentAvailable) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (patientType.isPriority) {
                            "Disabled by Admin — Not available for Regular, PWD, or Senior Citizen queues (${patientType.shortBadge} lane closed)."
                        } else {
                            "Disabled by Admin — Not available for Regular, PWD, or Senior Citizen queues."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Now Serving: ${summary?.nowServingNumber ?: "--"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${summary?.waitingCount ?: 0} waiting",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Button(
                onClick = onGetTicket,
                enabled = departmentAvailable && !walkInClosed,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (service.isEmergency) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                    disabledContainerColor = if (!departmentAvailable) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    disabledContentColor = if (!departmentAvailable) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("get_ticket_${service.id}")
            ) {
                Icon(
                    imageVector = if (!departmentAvailable || walkInClosed) {
                        Icons.Filled.Block
                    } else {
                        Icons.Filled.ConfirmationNumber
                    },
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        !departmentAvailable -> "Unavailable"
                        walkInClosed -> "Walk-In Queue Closed"
                        else -> "Get Queue Ticket"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun JoinQueueDialog(
    service: HospitalService,
    account: PatientAccount,
    settings: SystemSettings,
    departmentAvailable: Boolean,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (appointmentSlot: String?, notes: String?) -> Unit
) {
    val patientType = PatientType.fromRaw(account.patientType)
    val slots = remember { listOf("8:00 AM (Opening)", "9:30 AM", "11:00 AM", "1:30 PM") }
    var selectedSlot by remember {
        mutableStateOf(if (service.category == ServiceCategory.APPOINTMENT) slots.first() else null)
    }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = {
            Text(
                text = "Get Ticket: ${service.name}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Schedule: ${service.schedule}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Patient: ${account.fullName} (${patientType.label})",
                    style = MaterialTheme.typography.bodyLarge
                )
                if (!departmentAvailable) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "This department is currently disabled and not available for Regular, PWD, or Senior Citizen queues.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else if (settings.priorityLaneEnabled && patientType.isPriority) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Priority Lane Applied automatically for ${patientType.shortBadge}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                if (service.category == ServiceCategory.APPOINTMENT) {
                    Text(
                        text = "Choose Preferred Slot (Grace period: ${settings.appointmentGraceMinutes} min):",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        slots.forEach { slot ->
                            FilterChip(
                                selected = selectedSlot == slot,
                                onClick = { selectedSlot = slot },
                                label = { Text(slot) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Visit Note (Optional)") },
                    placeholder = { Text("e.g. Fasting lab or wheelchair needed") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedSlot, notes.takeIf { it.isNotBlank() }) },
                enabled = departmentAvailable && !isBusy,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("confirm_join_queue_button")
            ) {
                Text("Confirm & Get Number")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun PatientTicketHistoryContent(
    tickets: List<QueueTicket>,
    onCancelTicket: (QueueTicket) -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM dd, h:mm a", Locale.getDefault()) }

    if (tickets.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Filled.ConfirmationNumber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    )
                    Text("No Queue Tickets Yet", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Open the Services tab and tap Get Queue Ticket on any department to join a queue.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(tickets, key = { it.id }) { ticket ->
            val status = QueueStatus.fromRaw(ticket.status)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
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
                            text = ticket.ticketNumber,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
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
                    Text(ticket.serviceName, style = MaterialTheme.typography.titleMedium)
                    val dateText = ticket.createdAt?.toDate()?.let { formatter.format(it) } ?: "Just now"
                    Text(
                        text = "Issued: $dateText • ${PriorityLevel.fromRaw(ticket.priorityLevel).label}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!ticket.appointmentSlot.isNullOrBlank()) {
                        Text(
                            text = "Slot: ${ticket.appointmentSlot}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (status == QueueStatus.WAITING) {
                        OutlinedButton(
                            onClick = { onCancelTicket(ticket) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Cancel Ticket")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PatientProfileContent(
    profile: PatientAccount?,
    fallbackName: String,
    onEditRegistration: () -> Unit
) {
    val patientType = PatientType.fromRaw(profile?.patientType)
    val verification = VerificationStatus.fromRaw(profile?.verificationStatus)
    val idBitmap = remember(profile?.idPhotoPreview) { decodeIdPreviewBitmap(profile?.idPhotoPreview) }

    LazyColumn(
        modifier = Modifier.widthIn(max = 640.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when (patientType) {
                                PatientType.PWD -> Icons.Filled.AccessibleForward
                                PatientType.SENIOR_CITIZEN -> Icons.Filled.Elderly
                                PatientType.NORMAL -> Icons.Filled.Person
                            },
                            contentDescription = patientType.label,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = profile?.fullName ?: fallbackName,
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = patientType.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        color = if (verification == VerificationStatus.VERIFIED) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Status: ${verification.label}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    if (!profile?.idNumber.isNullOrBlank()) {
                        Text(
                            text = "ID Number: ${profile?.idNumber}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (!profile?.contactNumber.isNullOrBlank()) {
                        Text(
                            text = "Contact: ${profile?.contactNumber}",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    if (idBitmap != null) {
                        Text("Uploaded ID Card:", style = MaterialTheme.typography.titleMedium)
                        Image(
                            bitmap = idBitmap.asImageBitmap(),
                            contentDescription = "Patient Verification ID Photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    Button(
                        onClick = onEditRegistration,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("edit_patient_profile_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            if (profile == null) "Create Patient Account / Upload ID"
                            else "Update Classification or ID Card"
                        )
                    }
                }
            }
        }
    }
}
