package chat.spokemint.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.spokemint.android.ui.theme.CoralAlert
import chat.spokemint.android.ui.theme.ElectricBlue
import chat.spokemint.android.ui.theme.SpokemintEmerald
import chat.spokemint.android.ui.theme.SpokemintViolet

@Composable
fun SpokemintBrandMark(size: Dp = 36.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val brush = Brush.linearGradient(
            colors = listOf(ElectricBlue, SpokemintViolet, SpokemintEmerald),
            start = Offset.Zero,
            end = Offset(this.size.width, this.size.height)
        )
        drawRoundRect(
            brush = brush,
            cornerRadius = CornerRadius(this.size.width * 0.28f, this.size.width * 0.28f)
        )
        val barW = this.size.width * 0.11f
        val center = this.size.height / 2f
        val heights = listOf(0.32f, 0.56f, 0.26f)
        val xStarts = listOf(0.28f, 0.45f, 0.62f)
        for (i in 0..2) {
            val h = this.size.height * heights[i]
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(this.size.width * xStarts[i], center - h / 2f),
                size = Size(barW, h),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
fun OnlineStatusPill(onlineCount: Int, onlineLabel: String, connected: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = SpokemintEmerald.copy(alpha = 0.15f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (connected) SpokemintEmerald else Color(0xFFF59E0B))
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "$onlineCount $onlineLabel",
                color = SpokemintEmerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun AgeGateDialog(
    title: String,
    confirmLabel: String,
    submitting: Boolean,
    errorText: String?,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var birthYearInput by remember { mutableStateOf("2000") }
    var acceptedTerms by remember { mutableStateOf(true) }
    var acceptedDpdp by remember { mutableStateOf(true) }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(Icons.Default.Shield, contentDescription = null, tint = SpokemintEmerald)
        },
        title = {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Spokemint is strictly for adults aged 18+. Enter your birth year and confirm terms & privacy notice.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = birthYearInput,
                    onValueChange = { if (it.length <= 4) birthYearInput = it.filter(Char::isDigit) },
                    label = { Text("Birth Year (YYYY)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedTerms = !acceptedTerms }
                ) {
                    Checkbox(checked = acceptedTerms, onCheckedChange = { acceptedTerms = it })
                    Text("I am 18+ and accept Community Guidelines & Terms", fontSize = 13.sp)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { acceptedDpdp = !acceptedDpdp }
                ) {
                    Checkbox(checked = acceptedDpdp, onCheckedChange = { acceptedDpdp = it })
                    Text("I acknowledge ephemeral privacy & DPDP data notice", fontSize = 13.sp)
                }
                val shownErr = localError ?: errorText
                if (!shownErr.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(shownErr, color = CoralAlert, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting,
                onClick = {
                    val year = birthYearInput.toIntOrNull()
                    if (year == null || year < 1920 || year > 2025) {
                        localError = "Please enter a valid 4-digit birth year."
                    } else if (!acceptedTerms || !acceptedDpdp) {
                        localError = "Please confirm both checkboxes to enter."
                    } else {
                        localError = null
                        onConfirm(year)
                    }
                }
            ) {
                Text(if (submitting) "Verifying..." else confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ReportPartnerDialog(
    onSubmit: (category: String, explanation: String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories = listOf(
        "nudity" to "Nudity",
        "harassment" to "Harassment",
        "hate_speech" to "Hate Speech",
        "threats" to "Threats",
        "suspected_minor" to "Suspected Minor",
        "spam" to "Spam",
        "scams" to "Scams",
        "inappropriate" to "Inappropriate",
        "other" to "Other"
    )
    var selected by remember { mutableStateOf("harassment") }
    var explanation by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Flag, contentDescription = null, tint = CoralAlert) },
        title = { Text("Report & Auto-Block", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Reporting immediately ends the chat, blocks future matches with this peer, and creates a moderation review ticket.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                categories.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (code, label) ->
                            FilterChip(
                                selected = selected == code,
                                onClick = { selected = code },
                                label = { Text(label, fontSize = 12.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it.take(500) },
                    label = { Text("Optional context (no audio/video recorded)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CoralAlert),
                onClick = { onSubmit(selected, explanation) }
            ) {
                Text("Submit Report")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PostChatFeedbackDialog(
    onSubmit: (conn: Int, rel: Int, safety: Int, comment: String) -> Unit,
    onDismiss: () -> Unit
) {
    var connRating by remember { mutableIntStateOf(5) }
    var safetyRating by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFBBF24)) },
        title = { Text("Rate Call & Safety", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Connection Quality: $connRating / 5", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Rate $star",
                            tint = if (star <= connRating) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { connRating = star }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Safety Experience: $safetyRating / 5", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Safety $star",
                            tint = if (star <= safetyRating) SpokemintEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { safetyRating = star }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(300) },
                    label = { Text("Optional feedback") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(connRating, connRating, safetyRating, comment) }) {
                Text("Send Feedback")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Skip") }
        }
    )
}
