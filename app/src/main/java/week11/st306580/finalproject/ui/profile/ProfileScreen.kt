package week11.st306580.finalproject.ui.profile

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import week11.st306580.finalproject.viewmodel.ProfileViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = viewModel(),
    onLogout: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var fullName by remember { mutableStateOf("") }
    var dailyGoalMinutes by remember { mutableStateOf("") }
    var preferredDifficulty by remember { mutableStateOf("Medium") }
    var selectedSubjects by remember { mutableStateOf(listOf<String>()) }
    var newSubject by remember { mutableStateOf("") }

    var showTimePicker by remember { mutableStateOf(false) }
    val timePickerState = rememberTimePickerState(
        initialHour = uiState.reminderHour,
        initialMinute = uiState.reminderMinute,
        is24Hour = false
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.updateReminderSettings(context, true, uiState.reminderHour, uiState.reminderMinute)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadReminderSettings(context)
    }

    LaunchedEffect(uiState.profile) {
        uiState.profile?.let { profile ->
            fullName = profile.fullName
            dailyGoalMinutes = profile.dailyStudyGoalMinutes.toString()
            if (profile.preferredDifficulty.isNotBlank()) {
                preferredDifficulty = profile.preferredDifficulty
            }
            selectedSubjects = profile.selectedSubjects
        }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            snackbarHostState.showSnackbar("Profile saved successfully!")
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { error ->
            snackbarHostState.showSnackbar(error)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile & Settings") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = uiState.profile?.email ?: "",
                onValueChange = {},
                label = { Text("Email (Read-only)") },
                modifier = Modifier.fillMaxWidth(),
                enabled = false,
                singleLine = true
            )

            OutlinedTextField(
                value = dailyGoalMinutes,
                onValueChange = { dailyGoalMinutes = it },
                label = { Text("Daily Study Goal (Minutes: 10 - 600)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Preferred Difficulty",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Easy", "Medium", "Hard").forEach { difficulty ->
                        FilterChip(
                            selected = preferredDifficulty == difficulty,
                            onClick = { preferredDifficulty = difficulty },
                            label = { Text(difficulty) }
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Selected Subjects",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newSubject,
                        onValueChange = { newSubject = it },
                        label = { Text("Add Subject") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            if (newSubject.isNotBlank() && !selectedSubjects.contains(newSubject.trim())) {
                                selectedSubjects = selectedSubjects + newSubject.trim()
                                newSubject = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (selectedSubjects.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectedSubjects.forEach { subject ->
                            InputChip(
                                selected = false,
                                onClick = {},
                                label = { Text(subject) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            selectedSubjects = selectedSubjects.filter { it != subject }
                                        },
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove $subject"
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Daily Study Reminder Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Study Reminder",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Get notified at your chosen time every day",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.reminderEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.updateReminderSettings(context, true, uiState.reminderHour, uiState.reminderMinute)
                                    }
                                } else {
                                    viewModel.updateReminderSettings(context, false, uiState.reminderHour, uiState.reminderMinute)
                                }
                            }
                        )
                    }

                    if (uiState.reminderEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showTimePicker = true }
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reminder Time",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val formattedTime = String.format(
                                Locale.getDefault(),
                                "%02d:%02d",
                                uiState.reminderHour,
                                uiState.reminderMinute
                            )
                            OutlinedButton(onClick = { showTimePicker = true }) {
                                Text(formattedTime)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = {
                    val goalInt = dailyGoalMinutes.toIntOrNull() ?: 60
                    viewModel.updateProfile(
                        fullName = fullName,
                        dailyStudyGoalMinutes = goalInt,
                        preferredDifficulty = preferredDifficulty,
                        selectedSubjects = selectedSubjects
                    )
                },
                enabled = !uiState.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Save Profile")
                }
            }

            OutlinedButton(
                onClick = {
                    viewModel.logout()
                    onLogout()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Logout")
            }
        }

        if (showTimePicker) {
            AlertDialog(
                onDismissRequest = { showTimePicker = false },
                title = { Text("Select Reminder Time") },
                text = { TimePicker(state = timePickerState) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showTimePicker = false
                            viewModel.updateReminderSettings(
                                context,
                                uiState.reminderEnabled,
                                timePickerState.hour,
                                timePickerState.minute
                            )
                        }
                    ) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
                }
            )
        }
    }
}
