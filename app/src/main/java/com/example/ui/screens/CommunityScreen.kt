package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CommunityPost
import com.example.viewmodel.PhotoViewModel
import com.example.ui.theme.AmberGold
import com.example.ui.theme.NeonSkyBlue
import com.example.ui.theme.SlateGreyDark
import com.example.ui.theme.SlateGreyLight
import com.example.ui.theme.VibrantAqua
import com.example.ui.theme.SoftPink
import com.example.ui.theme.MutedAsh

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    viewModel: PhotoViewModel,
    onUseStyle: () -> Unit
) {
    val context = LocalContext.current
    val posts by viewModel.communityFeed.collectAsState(initial = emptyList())
    val trendingPosts by viewModel.trendingFeed.collectAsState(initial = emptyList())
    val isTrendingLoading by viewModel.isTrendingLoading.collectAsState()
    var activeTab by remember { mutableStateOf(0) } // 0 = ALL, 1 = TRENDING (7D)

    var selectedPostForComments by remember { mutableStateOf<CommunityPost?>(null) }
    var commentText by remember { mutableStateOf("") }
    
    var activePostForUse by remember { mutableStateOf<CommunityPost?>(null) }

    val photoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val post = activePostForUse
                if (post != null) {
                    viewModel.startEditingWithUri(context, uri, post.adjustments)
                    Toast.makeText(context, "Style recipe applied to your photo!", Toast.LENGTH_SHORT).show()
                    onUseStyle()
                }
            }
            activePostForUse = null
        }
    )

    val comments by viewModel.activePostComments.collectAsState()

    LaunchedEffect(selectedPostForComments) {
        val post = selectedPostForComments
        if (post != null) {
            viewModel.observeCommentsForPost(post)
        } else {
            viewModel.stopObservingComments()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Screen Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LUMINA DISCOVERY",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Trending Creator Recipes & Presets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedAsh
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            viewModel.refreshDiscoveryFeed()
                            Toast.makeText(context, "Sighting Lumina-Cloud style recipes...", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sync Cloud Styles",
                            tint = NeonSkyBlue,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ConnectWithoutContact,
                        contentDescription = "Community",
                        tint = AmberGold,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Beautiful Selection Tabs (All vs. Trending 7 Days)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .background(SlateGreyDark, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Tab 0: All Recipes
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeTab == 0) NeonSkyBlue else Color.Transparent)
                        .clickable { activeTab = 0 }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = if (activeTab == 0) Color.Black else Color.LightGray,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ALL RECIPES",
                            color = if (activeTab == 0) Color.Black else Color.LightGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                // Tab 1: Trending Over Last 7 Days
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeTab == 1) AmberGold else Color.Transparent)
                        .clickable { 
                            activeTab = 1
                            viewModel.refreshTrendingFeed()
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.TrendingUp,
                            contentDescription = null,
                            tint = if (activeTab == 1) Color.Black else Color.LightGray,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "TRENDING 7D",
                            color = if (activeTab == 1) Color.Black else Color.LightGray,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Feed List
            val displayedPosts = if (activeTab == 0) posts else trendingPosts
            val isLoading = if (activeTab == 0) posts.isEmpty() else isTrendingLoading

            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = if (activeTab == 0) NeonSkyBlue else AmberGold)
                        Text(
                            text = if (activeTab == 0) "Sighting Lumina-Cloud style recipes..." else "Ranking style trendsetters over the last 7 days...",
                            color = MutedAsh,
                            fontSize = 11.sp
                        )
                    }
                }
            } else if (displayedPosts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudQueue,
                            contentDescription = null,
                            tint = MutedAsh,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "No trending style posts yet in the last 7 days.",
                            color = Color.LightGray,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = { viewModel.refreshTrendingFeed() },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold)
                        ) {
                            Text("REFRESH", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(displayedPosts, key = { it.id }) { post ->
                        PostCardItem(
                            post = post,
                            onToggleLike = { viewModel.toggleLikePost(post) },
                            onCommentClicked = { selectedPostForComments = post },
                            onUsePreset = {
                                activePostForUse = post
                            }
                        )
                    }
                }
            }
        }

        if (activePostForUse != null) {
            val post = activePostForUse!!
            AlertDialog(
                onDismissRequest = { activePostForUse = null },
                title = { Text("Use Style of @${post.username}", color = Color.White, fontWeight = FontWeight.Bold) },
                containerColor = SlateGreyDark,
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Apply this artist's signature workspace adjustments (${post.presetNameUsed}) to your own photo. Select your source photo:",
                            color = Color.LightGray,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                },
                confirmButton = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                photoLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonSkyBlue),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("CHOOSE FROM GALLERY", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }

                        Button(
                            onClick = {
                                val sampleUrl = if (post.originalImageUrl.isNotBlank()) post.originalImageUrl else PhotoViewModel.SAMPLE_1
                                viewModel.startEditingWithSample(sampleUrl, "Recipe Demo", post.adjustments)
                                Toast.makeText(context, "Applied style to demo sample successfully!", Toast.LENGTH_SHORT).show()
                                activePostForUse = null
                                onUseStyle()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("TEST WITH SAMPLE IMAGE", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activePostForUse = null }) {
                        Text("CANCEL", color = Color.White, fontSize = 11.sp)
                    }
                }
            )
        }

        // Beautiful glassmorphism sliding Bottom Sheet for Comments drawer
        if (selectedPostForComments != null) {
            val post = selectedPostForComments!!

            Surface(
                color = SlateGreyDark,
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(400.dp)
                    .clickable(enabled = false) {} // block click-through
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Comments (${comments.size})",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        IconButton(onClick = { selectedPostForComments = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    Divider(color = SlateGreyLight, modifier = Modifier.padding(vertical = 8.dp))

                    // Comment Items
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        comments.forEach { rawComment ->
                            val parts = rawComment.split(": ", limit = 2)
                            val commenterName = parts.getOrNull(0) ?: "LuminaArtist"
                            val commentBody = parts.getOrNull(1) ?: rawComment

                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(NeonSkyBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(commenterName, fontSize = 11.sp, color = AmberGold, fontWeight = FontWeight.Bold)
                                    Text(commentBody, fontSize = 13.sp, color = Color.White)
                                }
                            }
                        }
                    }

                    // Input field
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            placeholder = { Text("Write a supportive comment...", color = MutedAsh) },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color.White),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = SlateGreyLight,
                                unfocusedContainerColor = SlateGreyLight,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))

                        IconButton(
                            onClick = {
                                if (commentText.isNotBlank()) {
                                    viewModel.addCommentToPost(post, commentText)
                                    commentText = ""
                                }
                            },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AmberGold)
                                .testTag("send_comment_button")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send comment", tint = Color.Black)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PostCardItem(
    post: CommunityPost,
    onToggleLike: () -> Unit,
    onCommentClicked: () -> Unit,
    onUsePreset: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SlateGreyDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Profile header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                androidx.compose.ui.graphics.Brush.radialGradient(
                                    colors = listOf(AmberGold, NeonSkyBlue)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(post.username, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Featured Pro Artist", color = NeonSkyBlue, fontSize = 10.sp)
                    }
                }

                // Follow button
                var isFollowing by remember { mutableStateOf(false) }
                Text(
                    text = if (isFollowing) "FOLLOWING" else "+ FOLLOW",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    color = if (isFollowing) Color.LightGray else NeonSkyBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isFollowing) SlateGreyLight else Color.Transparent)
                        .clickable { isFollowing = !isFollowing }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Edited Photo image representation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            ) {
                AsyncImage(
                    model = post.editedImageUrl,
                    contentDescription = post.description,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // Used Recipe label overlay
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = "Preset Recipe", tint = AmberGold, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(post.presetNameUsed, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            // Caption Description
            Text(
                text = post.description,
                color = Color.LightGray,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )

            // Dynamic Interactions Row (Like, Comment, Copy Recipe)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.25f))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Like item
                    IconButton(onClick = onToggleLike) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (post.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (post.isLiked) SoftPink else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(post.likesCount.toString(), color = Color.White, fontSize = 12.sp)
                        }
                    }

                    // Comment item
                    IconButton(onClick = onCommentClicked) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(post.commentsCount.toString(), color = Color.White, fontSize = 12.sp)
                        }
                    }
                }

                // Copy and Use preset recipe button
                Button(
                    onClick = onUsePreset,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy Preset", tint = Color.Black, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("USE PRESET", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp)
                }
            }
        }
    }
}
