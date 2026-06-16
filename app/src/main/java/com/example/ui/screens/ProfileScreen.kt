package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.PhotoViewModel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.SlateGreyDark
import com.example.ui.theme.SlateGreyLight
import com.example.ui.theme.VibrantAqua
import com.example.ui.theme.ClearWhite
import com.example.ui.theme.MutedAsh

@Composable
fun ProfileScreen(
    viewModel: PhotoViewModel
) {
    val artistName by viewModel.artistName.collectAsState()
    val userPlan by viewModel.userPlan.collectAsState()
    val cloudUsage by viewModel.cloudUsagePercent.collectAsState()
    val sharedCount by viewModel.communitySharedCount.collectAsState()
    val projects by viewModel.allProjects.collectAsState(initial = emptyList())
    
    val isCloudUserSignedIn by viewModel.isCloudUserSignedIn.collectAsState()
    val cloudUserEmail by viewModel.cloudUserEmail.collectAsState()
    val firebaseSyncStatus by viewModel.firebaseSyncStatus.collectAsState()

    var syncInProgress by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var tempArtistName by remember { mutableStateOf("") }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit Artist Profile", color = Color.White) },
            containerColor = SlateGreyDark,
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Change your display artist identity name in Lumina Creative Cloud:", color = Color.LightGray, fontSize = 12.sp)
                    OutlinedTextField(
                        value = tempArtistName,
                        onValueChange = { tempArtistName = it },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonSkyBlue,
                            unfocusedBorderColor = SlateGreyLight,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempArtistName.isNotBlank()) {
                            viewModel.updateArtistName(tempArtistName)
                        }
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue)
                ) {
                    Text("SAVE TO DATABASE", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("CANCEL", color = Color.White)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        // Profile Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(SlateGreyDark)
                    .border(2.dp, NeonSkyBlue, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PhotoCamera, contentDescription = "Avatar", tint = NeonSkyBlue, modifier = Modifier.size(32.dp))
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = artistName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            tempArtistName = artistName
                            showRenameDialog = true
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Profile Name",
                            tint = NeonSkyBlue,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = if (userPlan == "PRO") "LUMINA PRO MEMBER" else "FREE CREATOR MASTER",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (userPlan == "PRO") AmberGold else MutedAsh,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
            }
        }

        Divider(color = SlateGreyDark, modifier = Modifier.padding(bottom = 16.dp))

        // Real-Time Firebase Database Connection info
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Studio Artist Database Sync",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isCloudUserSignedIn && cloudUserEmail != "Anonymous Studio Artist") VibrantAqua else AmberGold)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = firebaseSyncStatus,
                                color = if (isCloudUserSignedIn && cloudUserEmail != "Anonymous Studio Artist") VibrantAqua else Color.LightGray,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.Default.CloudQueue,
                        contentDescription = "Cloud Identity",
                        tint = NeonSkyBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                
                if (isCloudUserSignedIn && cloudUserEmail != "Anonymous Studio Artist" && !cloudUserEmail.isNullOrBlank()) {
                    Text(
                        text = "Linked Email: $cloudUserEmail",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { viewModel.disconnectCloudAccount() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(28.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("SIGN OUT / DISCONNECT", color = Color.Red, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    var loginEmail by remember { mutableStateOf("") }
                    var loginPassword by remember { mutableStateOf("") }
                    var authError by remember { mutableStateOf<String?>(null) }
                    var authSuccess by remember { mutableStateOf<String?>(null) }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Link your account to save your custom artist name, presets, and Lumina licensing level straight to the safe Firebase Database.",
                            color = Color.LightGray,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                        
                        OutlinedTextField(
                            value = loginEmail,
                            onValueChange = { loginEmail = it },
                            label = { Text("Artist Email", fontSize = 11.sp, color = Color.Gray) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonSkyBlue,
                                unfocusedBorderColor = SlateGreyLight,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        )

                        OutlinedTextField(
                            value = loginPassword,
                            onValueChange = { loginPassword = it },
                            label = { Text("Password (6+ characters)", fontSize = 11.sp, color = Color.Gray) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NeonSkyBlue,
                                unfocusedBorderColor = SlateGreyLight,
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        )

                        Button(
                            onClick = {
                                authError = null
                                authSuccess = null
                                if (loginEmail.isBlank() || loginPassword.length < 6) {
                                    authError = "Provide a valid email and 6+ character password."
                                    return@Button
                                }
                                viewModel.authenticateCloudArtist(
                                    email = loginEmail,
                                    pin = loginPassword,
                                    onSuccess = {
                                        authSuccess = "Attached Workspace database successfully!"
                                    },
                                    onFailure = { err ->
                                        authError = err
                                    }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                            modifier = Modifier.fillMaxWidth().height(32.dp),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text("LINK / SYNC ACCOUNT", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        authError?.let { Text(it, color = Color.Red, fontSize = 10.sp) }
                        authSuccess?.let { Text(it, color = VibrantAqua, fontSize = 10.sp) }
                    }
                }
            }
        }

        // Subscription Tier Panel
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Your License Plan",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (userPlan == "PRO") AmberGold else SlateGreyLight)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = userPlan,
                            color = if (userPlan == "PRO") Color.Black else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (userPlan != "PRO") {
                    Text(
                        text = "Unlock professional HSL Color Wheels, Lens Blur Bokeh simulators, background layers, custom unlimited presets, and secure online Firestore database sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.subscribePro() },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upgrade_pro_button")
                    ) {
                        Icon(Icons.Default.WorkspacePremium, contentDescription = "Upgrade", tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("UPGRADE TO LUMINA PRO", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Verified, contentDescription = "Verified", tint = AmberGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "All Premium editing options, community benefits, and sync vectors are active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Profile Statistics
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatsBox(
                name = "Projects Edited",
                count = projects.size.toString(),
                icon = Icons.Default.PhotoLibrary,
                modifier = Modifier.weight(1f)
            )
            StatsBox(
                name = "Community Shares",
                count = sharedCount.toString(),
                icon = Icons.Default.Share,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(120.dp))
    }
}

@Composable
fun StatsBox(
    name: String,
    count: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = name, tint = NeonSkyBlue)
            Spacer(modifier = Modifier.height(8.dp))
            Text(count, style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(name, style = MaterialTheme.typography.bodySmall, color = MutedAsh)
        }
    }
}


