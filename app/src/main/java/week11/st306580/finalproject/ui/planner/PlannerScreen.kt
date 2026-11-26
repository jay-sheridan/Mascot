package week11.st306580.finalproject.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.Timestamp
import week11.st306580.finalproject.data.model.StudyPlan
import week11.st306580.finalproject.viewmodel.PlannerViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    viewModel: PlannerViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    var showBottomSheet by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<StudyPlan?>(null) }

    val dayNameFormat = SimpleDateFormat("EEE", Locale.getDefault())
    val dayNumFormat = SimpleDateFormat("d", Locale.getDefault())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Study Planner") }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingPlan = null
                    showBottomSheet = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = "Add study session") },
                text = { Text("+ Add study session") }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.previousWeek() }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Week")
                        }

                        Text(
                            text = if (uiState.weekDays.isNotEmpty()) {
                                val start = SimpleDateFormat("MMM d", Locale.getDefault()).format(uiState.weekDays.first())
                                val end = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(uiState.weekDays.last())
                                "$start - $end"
                            } else {
                                "Week"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        IconButton(onClick = { viewModel.nextWeek() }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Next Week")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        uiState.weekDays.forEach { date ->
                            val isSelected = isSameDay(date, uiState.selectedDate)
                            val dayName = dayNameFormat.format(date)
                            val dayNum = dayNumFormat.format(date)

                            Column(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable { viewModel.selectDate(date) }
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = dayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = dayNum,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Study Sessions",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (uiState.plans.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No study sessions planned for this day.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.plans) { plan ->
                        StudyPlanCard(
                            plan = plan,
                            onCardClick = {
                                editingPlan = plan
                                showBottomSheet = true
                            },
                            onToggleComplete = { viewModel.toggleComplete(plan) }
                        )
                    }
                }
            }
        }
    }

    if (showBottomSheet) {
        StudyPlanBottomSheet(
            planToEdit = editingPlan,
            userSubjects = uiState.userSubjects,
            selectedDate = uiState.selectedDate,
            onDismiss = { showBottomSheet = false },
            onSave = { title, subject, topic, studyDate, duration ->
                if (editingPlan == null) {
                    viewModel.addPlan(title, subject, topic, studyDate, duration)
                } else {
                    viewModel.updatePlan(
                        editingPlan!!.copy(
                            title = title,
                            subject = subject,
                            topic = topic,
                            studyDate = studyDate,
                            durationMinutes = duration
                        )
                    )
                }
                showBottomSheet = false
            },
            onDelete = { planId ->
                viewModel.deletePlan(planId)
                showBottomSheet = false
            },
            errorMessage = uiState.errorMessage
        )
    }
}

@Composable
fun StudyPlanCard(
    plan: StudyPlan,
    onCardClick: () -> Unit,
    onToggleComplete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() },
        colors = CardDefaults.cardColors(
            containerColor = if (plan.status == "completed")
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            else
                MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = plan.subject,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = plan.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (plan.topic.isNotBlank()) {
                    Text(
                        text = "Topic: ${plan.topic}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Duration: ${plan.durationMinutes} mins",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Checkbox(
                checked = plan.status == "completed",
                onCheckedChange = { onToggleComplete() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyPlanBottomSheet(
    planToEdit: StudyPlan?,
    userSubjects: List<String>,
    selectedDate: Date,
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, topic: String, studyDate: Timestamp, duration: Int) -> Unit,
    onDelete: (planId: String) -> Unit,
    errorMessage: String?
) {
    var title by remember { mutableStateOf(planToEdit?.title ?: "") }
    var subject by remember { mutableStateOf(planToEdit?.subject ?: (userSubjects.firstOrNull() ?: "")) }
    var topic by remember { mutableStateOf(planToEdit?.topic ?: "") }
    var durationMinutes by remember { mutableStateOf(planToEdit?.durationMinutes?.toString() ?: "30") }

    val calendar = Calendar.getInstance().apply {
        if (planToEdit != null) {
            time = planToEdit.studyDate.toDate()
        } else {
            time = selectedDate
        }
    }
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH)
    val day = calendar.get(Calendar.DAY_OF_MONTH)
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    val minute = calendar.get(Calendar.MINUTE)

    var localError by remember { mutableStateOf<String?>(null) }
    var subjectExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (planToEdit == null) "Add Study Session" else "Edit Study Session",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            ExposedDropdownMenuBox(
                expanded = subjectExpanded,
                onExpandedChange = { subjectExpanded = !subjectExpanded }
            ) {
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectExpanded) },
                    singleLine = true
                )
                val options = if (userSubjects.isNotEmpty()) userSubjects else listOf("Mathematics", "Physics", "Computer Science", "History", "Literature")
                ExposedDropdownMenu(
                    expanded = subjectExpanded,
                    onDismissRequest = { subjectExpanded = false }
                ) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                subject = option
                                subjectExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Topic (Optional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = durationMinutes,
                onValueChange = { durationMinutes = it },
                label = { Text("Duration (Minutes)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = "$year-${month + 1}-$day",
                    onValueChange = {},
                    label = { Text("Date") },
                    modifier = Modifier.weight(1f),
                    enabled = false
                )
                OutlinedTextField(
                    value = String.format(Locale.getDefault(), "%02d:%02d", hour, minute),
                    onValueChange = {},
                    label = { Text("Time") },
                    modifier = Modifier.weight(1f),
                    enabled = false
                )
            }

            if (localError != null || errorMessage != null) {
                Text(
                    text = localError ?: errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (planToEdit != null) {
                    OutlinedButton(
                        onClick = { onDelete(planToEdit.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                }

                Button(
                    onClick = {
                        val durationInt = durationMinutes.toIntOrNull() ?: 0
                        if (title.isBlank() || subject.isBlank()) {
                            localError = "Title and subject cannot be blank."
                            return@Button
                        }
                        if (durationInt <= 0) {
                            localError = "Duration must be greater than 0 minutes."
                            return@Button
                        }

                        val targetCal = Calendar.getInstance().apply {
                            set(year, month, day, hour, minute, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        val timestamp = Timestamp(targetCal.time)
                        onSave(title.trim(), subject.trim(), topic.trim(), timestamp, durationInt)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text("Save")
                }
            }
        }
    }
}

private fun isSameDay(date1: Date, date2: Date): Boolean {
    val cal1 = Calendar.getInstance().apply { time = date1 }
    val cal2 = Calendar.getInstance().apply { time = date2 }
    return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
            cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR)
}
