package com.example.ui.screens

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
    onUsePreset: (String) -> Unit
) {
    val posts by viewModel.communityFeed.collectAsState(initial = emptyList())
    var selectedPostForComments by remember { mutableStateOf<CommunityPost?>(null) }
    var commentText by remember { mutableStateOf("") }
    
    // Simple custom local state to track mock comments on selected post
    val localCommentsMap = remember {
        mutableStateMapOf<Int, List<String>>().apply {
            put(1, listOf("Stunning tones! Love the greens", "Is this taken on Sony?", "Wow, incredible composition"))
            put(2, listOf("Incredible highlights", "This is gorgeous, downloading preset right now!", "Vibrance is perfect"))
            put(3, listOf("Analog grain looks super moody", "Love it! Great job!"))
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

                Icon(
                    imageVector = Icons.Default.ConnectWithoutContact,
                    contentDescription = "Community",
                    tint = AmberGold,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Feed List
            if (posts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = AmberGold)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(posts, key = { it.id }) { post ->
                        PostCardItem(
                            post = post,
                            onToggleLike = { viewModel.toggleLikePost(post) },
                            onCommentClicked = { selectedPostForComments = post },
                            onUsePreset = {
                                onUsePreset(post.presetNameUsed)
                            }
                        )
                    }
                }
            }
        }

        // Beautiful glassmorphism sliding Bottom Sheet for Comments drawer
        if (selectedPostForComments != null) {
            val post = selectedPostForComments!!
            val comments = localCommentsMap[post.id] ?: emptyList()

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
                        comments.forEach { comment ->
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Gray),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text("LuminaEditorUser", fontSize = 11.sp, color = NeonSkyBlue, fontWeight = FontWeight.Bold)
                                    Text(comment, fontSize = 13.sp, color = Color.White)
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
                                    val nextList = comments + commentText
                                    localCommentsMap[post.id] = nextList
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
