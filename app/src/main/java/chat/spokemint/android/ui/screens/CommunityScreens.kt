package chat.spokemint.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chat.spokemint.android.ui.MainUiState
import chat.spokemint.android.ui.SpokemintViewModel
import chat.spokemint.android.ui.theme.SpokemintEmerald

@Composable
fun RoomsScreen(state: MainUiState, viewModel: SpokemintViewModel) {
    LaunchedEffect(Unit) {
        viewModel.loadRooms()
    }

    val activeSlug = state.activeRoomSlug
    if (activeSlug != null) {
        var roomInput by remember { mutableStateOf("") }
        val roomListState = rememberLazyListState()
        LaunchedEffect(state.roomMessages.size) {
            if (state.roomMessages.isNotEmpty()) {
                roomListState.animateScrollToItem(state.roomMessages.size - 1)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#$activeSlug", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                OutlinedButton(onClick = { viewModel.leaveRoom() }) { Text("Leave Room") }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                state = roomListState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.roomMessages, key = { it.id }) { m ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(m.sender, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SpokemintEmerald)
                            Text(m.body, fontSize = 14.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = roomInput,
                    onValueChange = { roomInput = it },
                    placeholder = { Text("Say hello in #$activeSlug...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = roomInput.isNotBlank(),
                    onClick = {
                        viewModel.sendRoomMessage(roomInput)
                        roomInput = ""
                    }
                ) { Text("Send") }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Community Topic Rooms", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "Moderated text lounges synced directly with your Django Channels backend.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
        }
        items(state.rooms, key = { it.id }) { room ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(room.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(room.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${room.languageCode.uppercase()} • ${room.activeMembers}/${room.maxCapacity} members",
                            fontSize = 11.sp,
                            color = SpokemintEmerald
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(onClick = { viewModel.joinRoom(room.slug) }) { Text("Join") }
                }
            }
        }
    }
}

@Composable
fun FriendsAndPremiumScreen(state: MainUiState, viewModel: SpokemintViewModel) {
    LaunchedEffect(Unit) {
        viewModel.loadFriends()
        viewModel.loadPlans()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Friends & Reconnect", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        val dash = state.friendsDashboard
        if (dash?.requiresAccountForFriends == true) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Anonymous mode active. Register or sign in via Settings to manage persistent friend connections with mutual consent.",
                    fontSize = 13.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else if (dash != null) {
            if (dash.incomingRequests.isNotEmpty()) {
                Text("Pending Requests", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                dash.incomingRequests.forEach { req ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(req.fromAlias, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.respondFriendRequest(req.id, "accept") }) { Text("Accept") }
                                OutlinedButton(onClick = { viewModel.respondFriendRequest(req.id, "decline") }) { Text("Decline") }
                            }
                        }
                    }
                }
            }
            Text("Friends (${dash.friends.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (dash.friends.isEmpty()) {
                Text("No friends added yet.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                dash.friends.forEach { friend ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(friend.peerAlias, fontWeight = FontWeight.Bold)
                            Text(
                                if (friend.isOnline) "Online" else "Offline",
                                color = if (friend.isOnline) SpokemintEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Spokemint Premium", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { viewModel.restorePurchases() }) { Text("Restore", fontSize = 12.sp) }
        }
        state.plans.forEach { plan ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(plan.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${plan.displayPriceInr} • ${plan.displayPriceUsd}", color = SpokemintEmerald, fontSize = 13.sp)
                        }
                        if (plan.code != "free") {
                            Button(onClick = { viewModel.createPlanOrder(plan.code) }) {
                                Text("Upgrade")
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    plan.features.forEach { feat ->
                        Text("• $feat", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
