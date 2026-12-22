package chat.spokemint.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.spokemint.android.core.i18n.AppCopy
import chat.spokemint.android.core.i18n.AppStrings
import chat.spokemint.android.ui.MainUiState
import chat.spokemint.android.ui.SpokemintViewModel
import chat.spokemint.android.ui.theme.CoralAlert
import chat.spokemint.android.ui.theme.SpokemintEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    copy: AppCopy,
    state: MainUiState,
    viewModel: SpokemintViewModel
) {
    LaunchedEffect(Unit) {
        viewModel.loadBlockedAndTickets()
    }

    var serverUrlDraft by remember(state.serverUrl) { mutableStateOf(state.serverUrl) }
    var displayNameDraft by remember(state.actor.profile.displayName) { mutableStateOf(state.actor.profile.displayName) }
    var bioDraft by remember(state.actor.profile.bio) { mutableStateOf(state.actor.profile.bio) }
    var countryVisible by remember(state.actor.profile.countryVisibility) { mutableStateOf(state.actor.profile.countryVisibility) }

    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var handleInput by remember { mutableStateOf("") }
    var isRegisterMode by remember { mutableStateOf(false) }

    var supportSubject by remember { mutableStateOf("") }
    var supportMsg by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(copy.settingsTitle, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        // 1. Django Server URL Override Card (Emulator / LAN / Cloudflare Tunnel)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backend Server Connection", fontWeight = FontWeight.Bold)
                Text(
                    "Default emulator: http://10.0.2.2:8080 • Or paste LAN IP / Cloudflare HTTPS link.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = serverUrlDraft,
                    onValueChange = { serverUrlDraft = it },
                    label = { Text("Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        state.serverStatusSummary ?: "WebSocket: ${state.wsConnectionState}",
                        fontSize = 12.sp,
                        color = SpokemintEmerald
                    )
                    Button(onClick = { viewModel.updateServerUrl(serverUrlDraft) }) {
                        Text("Apply & Connect")
                    }
                }
            }
        }

        // 2. Account Auth Card (Anonymous or Registered JWT)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Account (${state.actor.actorType.uppercase()})", fontWeight = FontWeight.Bold)
                if (state.actor.actorType == "registered") {
                    Text("Signed in: ${state.actor.email ?: state.actor.publicId}", fontSize = 13.sp, color = SpokemintEmerald)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.logoutAndResetGuest() }) { Text("Sign Out") }
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                            onClick = { showDeleteConfirm = true }
                        ) { Text("Delete Account") }
                    }
                } else {
                    Text(
                        "Guest ID: ${state.actor.publicId}. Sign in or create an account to keep friends & premium.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !isRegisterMode, onClick = { isRegisterMode = false }, label = { Text("Sign In") })
                        FilterChip(selected = isRegisterMode, onClick = { isRegisterMode = true }, label = { Text("Register") })
                    }
                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (isRegisterMode) {
                        OutlinedTextField(
                            value = handleInput,
                            onValueChange = { handleInput = it },
                            label = { Text("Display Handle") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password (min 10 chars for signup)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = emailInput.isNotBlank() && passwordInput.isNotBlank(),
                        onClick = {
                            if (isRegisterMode) {
                                viewModel.registerWithEmail(emailInput.trim(), passwordInput, handleInput.trim())
                            } else {
                                viewModel.loginWithEmail(emailInput.trim(), passwordInput)
                            }
                        }
                    ) {
                        Text(if (isRegisterMode) "Create Account" else "Sign In")
                    }
                }
            }
        }

        // 3. Profile & Privacy
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Profile & Privacy", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = displayNameDraft,
                    onValueChange = { displayNameDraft = it.take(40) },
                    label = { Text("Display Alias") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bioDraft,
                    onValueChange = { bioDraft = it.take(180) },
                    label = { Text("Short Bio") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show Country Flag to Matches", fontSize = 13.sp)
                    Switch(
                        checked = countryVisible != "hidden",
                        onCheckedChange = { countryVisible = if (it) "public" else "hidden" }
                    )
                }
                Button(onClick = { viewModel.saveProfile(displayNameDraft, bioDraft, countryVisible) }) {
                    Text("Save Profile")
                }
            }
        }

        // 4. Appearance & 13 Languages (including Arabic RTL)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dark Navy Theme", fontWeight = FontWeight.Bold)
                    Switch(checked = state.darkMode, onCheckedChange = { viewModel.setDarkMode(it) })
                }
                Text("App Language (Supports Arabic RTL)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppStrings.supportedLanguages.forEach { (code, label) ->
                        FilterChip(
                            selected = state.languageCode == code,
                            onClick = { viewModel.setLanguage(code) },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }
            }
        }

        // 5. Blocked Users Management
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Blocked Accounts (${state.blockedUsers.size})", fontWeight = FontWeight.Bold)
                if (state.blockedUsers.isEmpty()) {
                    Text("You have not blocked any partners.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.blockedUsers.forEach { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(b.reason.ifBlank { "Blocked user" }, fontSize = 13.sp)
                            Text(
                                "Unblock",
                                color = SpokemintEmerald,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable { viewModel.unblockUser(b.id) }
                            )
                        }
                    }
                }
            }
        }

        // 6. Help & Support Tickets
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Help & Support", fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = supportSubject,
                    onValueChange = { supportSubject = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = supportMsg,
                    onValueChange = { supportMsg = it },
                    label = { Text("Describe issue or safety appeal") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = supportSubject.length >= 3 && supportMsg.length >= 10,
                    onClick = {
                        viewModel.submitSupportTicket(supportSubject, supportMsg)
                        supportSubject = ""
                        supportMsg = ""
                    }
                ) { Text("Submit Support Ticket") }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account Permanently?") },
            text = { Text("Your login credentials and profile will be erased immediately. Minimal safety/moderation records follow DPDP retention policy.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAccount()
                    }
                ) { Text("Delete Forever") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
