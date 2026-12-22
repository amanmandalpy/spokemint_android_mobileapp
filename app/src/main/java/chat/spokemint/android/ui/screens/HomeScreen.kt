package chat.spokemint.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.spokemint.android.core.i18n.AppCopy
import chat.spokemint.android.ui.MainUiState
import chat.spokemint.android.ui.components.OnlineStatusPill
import chat.spokemint.android.ui.components.SpokemintBrandMark
import chat.spokemint.android.ui.theme.ElectricBlue
import chat.spokemint.android.ui.theme.SpokemintEmerald
import chat.spokemint.android.ui.theme.SpokemintViolet

@Composable
fun SplashAndOnboardingScreen(
    copy: AppCopy,
    state: MainUiState,
    onContinue: () -> Unit,
    onRetryConnect: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SpokemintBrandMark(size = 84.dp)
        Spacer(Modifier.height(20.dp))
        Text("Spokemint", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        Text(
            copy.heroTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            copy.heroSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Safety & Privacy Standards", fontWeight = FontWeight.Bold)
                Text("• 18+ Adult eligibility verified on server before matchmaking.", fontSize = 13.sp)
                Text("• Ephemeral default: private messages & calls are not recorded.", fontSize = 13.sp)
                Text("• Hardware stays off until you grant mic/camera permission.", fontSize = 13.sp)
                Text("• 1-tap Report & Block available in every active chat.", fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(24.dp))

        if (!state.initError.isNullOrBlank()) {
            Text(
                state.initError,
                color = MaterialTheme.colorScheme.error,
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onRetryConnect) { Text("Retry Connection") }
                OutlinedButton(onClick = onOpenSettings) { Text("Server URL") }
            }
        } else {
            Button(
                enabled = !state.initializing,
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    if (state.initializing) "Connecting..." else "Continue to Spokemint",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    copy: AppCopy,
    state: MainUiState,
    onSelectMode: (String) -> Unit,
    onSelectDiscovery: (String) -> Unit,
    onSelectLanguageFilter: (String) -> Unit,
    onToggleInterest: (String) -> Unit,
    onSelectGenderFilter: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartChat: () -> Unit
) {
    val startLabel = when (state.activeMode) {
        "text" -> copy.startText
        "voice" -> copy.startVoice
        else -> copy.startVideo
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpokemintBrandMark(size = 34.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Spokemint", fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text(
                        "${state.actor.profile.displayName} • ${if (state.actor.isPremium) "Premium" else "Free"}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OnlineStatusPill(
                    onlineCount = state.presence.onlineTotal,
                    onlineLabel = copy.onlineNow,
                    connected = state.wsConnectionState == "connected"
                )
                IconButton(onClick = onToggleTheme) {
                    Icon(
                        if (state.darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                        contentDescription = "Toggle theme"
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Hero Banner
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    copy.heroTitle,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 28.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    copy.heroSubtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))

                // Mode Selection Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeCard(
                        title = copy.textChat,
                        subtitle = "Instant",
                        icon = Icons.AutoMirrored.Filled.Message,
                        selected = state.activeMode == "text",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectMode("text") }
                    )
                    ModeCard(
                        title = copy.voiceChat,
                        subtitle = "HD Audio",
                        icon = Icons.Default.Mic,
                        selected = state.activeMode == "voice",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectMode("voice") }
                    )
                    ModeCard(
                        title = copy.videoChat,
                        subtitle = "WebRTC",
                        icon = Icons.Default.Videocam,
                        selected = state.activeMode == "video",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectMode("video") }
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Primary CTA adapting cleanly to Text / Voice / Video
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .background(
                            brush = Brush.horizontalGradient(listOf(ElectricBlue, SpokemintViolet)),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onStartChat() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            startLabel,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Discovery Strategy & Preferences
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Discovery Strategy", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "random" to "Random",
                        "shared_interests" to "Interests",
                        "language_exchange" to "Language"
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = state.discoveryMode == code,
                            onClick = { onSelectDiscovery(code) },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Match Language", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("any" to "Any", "en" to "EN", "hi" to "HI", "es" to "ES", "ar" to "AR").forEach { (code, label) ->
                        FilterChip(
                            selected = state.preferredLanguage == code,
                            onClick = { onSelectLanguageFilter(code) },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Partner Preference (Self-Declared)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("anyone" to "Anyone", "female" to "Female", "male" to "Male").forEach { (code, label) ->
                        val locked = code != "anyone" && !state.actor.entitlement.canFilterGender
                        FilterChip(
                            selected = state.preferredGender == code,
                            onClick = { onSelectGenderFilter(code) },
                            leadingIcon = if (locked) {
                                { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp)) }
                            } else null,
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Shared Topic Interests (Optional)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                val interestList = state.bootstrap.interests.takeIf { it.isNotEmpty() } ?: listOf(
                    chat.spokemint.android.core.model.OptionItem("music", "Music"),
                    chat.spokemint.android.core.model.OptionItem("gaming", "Gaming"),
                    chat.spokemint.android.core.model.OptionItem("technology", "Technology"),
                    chat.spokemint.android.core.model.OptionItem("travel", "Travel"),
                    chat.spokemint.android.core.model.OptionItem("language_learning", "Language Learning"),
                    chat.spokemint.android.core.model.OptionItem("movies", "Movies"),
                    chat.spokemint.android.core.model.OptionItem("sports", "Sports"),
                    chat.spokemint.android.core.model.OptionItem("education", "Education")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    interestList.take(12).forEach { item ->
                        FilterChip(
                            selected = item.code in state.selectedInterests,
                            onClick = { onToggleInterest(item.code) },
                            label = { Text("#${item.label}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Safety Notice Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SpokemintEmerald.copy(alpha = 0.1f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, contentDescription = null, tint = SpokemintEmerald)
                Spacer(Modifier.width(10.dp))
                Text(
                    "18+ Adults Only • Hardware stays off until you start a Voice/Video call. Report & Block always accessible.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) ElectricBlue.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) ElectricBlue else Color.Transparent
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
            Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
