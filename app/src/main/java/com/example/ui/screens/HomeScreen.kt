package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.network.PeerDevice
import com.example.network.TransferStatus
import com.example.ui.SwiftDropViewModel
import com.example.ui.components.GlassCard
import com.example.ui.components.NetworkRadarRipple
import com.example.ui.components.SpeedWaveGraph
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.util.Log

import com.google.zxing.MultiFormatReader
import com.google.zxing.DecodeHintType
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import androidx.camera.core.Preview
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: SwiftDropViewModel) {
    val localName by viewModel.localDeviceName.collectAsState()
    val peerDevices by viewModel.peerDevices.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val wifiSsid by viewModel.wifiSsid.collectAsState()
    val selectedFileName by viewModel.selectedFileName.collectAsState()
    val selectedFileSize by viewModel.selectedFileSize.collectAsState()
    val sessionState by viewModel.sessionState.collectAsState()
    val logs by viewModel.filteredHistory.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val currentScreen by viewModel.currentScreen.collectAsState()

    // Shadowing Neon colors with dynamic Material 3 color Scheme
    val NeonCyan = MaterialTheme.colorScheme.secondary
    val NeonPurple = MaterialTheme.colorScheme.primary
    val NeonPink = MaterialTheme.colorScheme.tertiary

    var showNicknameDialog by remember { mutableStateOf(false) }
    var nicknameInput by remember { mutableStateOf("") }
    var showHistoryLogs by remember { mutableStateOf(false) }
    var historyTabSelection by remember { mutableStateOf("RECEIVED") }

    val sentLogs = remember(logs) { logs.filter { it.direction == "SEND" } }
    val receivedLogs = remember(logs) { logs.filter { it.direction == "RECEIVE" } }

    var showQrScanner by remember { mutableStateOf(false) }
    var showIpDialog by remember { mutableStateOf(false) }
    var manualIpInput by remember { mutableStateOf("") }
    var logoExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("MM/dd HH:mm", Locale.getDefault()) }

    val selectedFiles by viewModel.selectedFiles.collectAsState()
    val localProfileImageUri by viewModel.localProfileImageUri.collectAsState()

    // System File selector
    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.selectMultipleFiles(uris)
        }
    }

    // Gallery selector for profile DP
    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.changeProfileImage(uri)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        Color.Black
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // ================== TOP BAR BRAND HEADER ==================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (currentScreen != "home") {
                        IconButton(
                            onClick = { viewModel.navigateTo("home") },
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    val infiniteTransition = rememberInfiniteTransition(label = "LogoPulse")
                    val pulseScale by infiniteTransition.animateFloat(
                        initialValue = 0.96f,
                        targetValue = 1.04f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1500, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "LogoPulseScale"
                    )

                    val animatedLogoWidth by animateDpAsState(
                        targetValue = if (logoExpanded) 120.dp else 52.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "WidgetExpansionSize"
                    )

                    val animatedRotation by animateFloatAsState(
                        targetValue = if (logoExpanded) 360f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "WidgetExpansionRotation"
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { logoExpanded = !logoExpanded }
                            .padding(6.dp)
                    ) {
                        Image(
                            painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_premium_logo),
                            contentDescription = "SwiftDrop Logo",
                            modifier = Modifier
                                .size(animatedLogoWidth)
                                .scale(if (logoExpanded) 1f else pulseScale)
                                .graphicsLayer {
                                    rotationZ = animatedRotation
                                }
                        )

                        if (!logoExpanded) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Swift",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        letterSpacing = (-0.5).sp
                                    )
                                    Text(
                                        "Drop",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        color = NeonCyan,
                                        letterSpacing = (-0.5).sp
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 1.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(AccentTeal)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (wifiSsid.isNotEmpty()) wifiSsid else "Disconnected From Network",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            // Expanded quick stats info mimicking OnePlus premium details
                            Column(
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Text(
                                    "SWIFTDROP INSTANT WIDGET",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.primary,
                                    letterSpacing = 1.5.sp
                                )
                                Text(
                                    "Peer-to-Peer Hub",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (wifiSsid.isNotEmpty()) "SSID: $wifiSsid" else "Wi-Fi: Disconnected",
                                    fontSize = 11.sp,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Micro Theme indicator pill
                    Text(
                        text = themeMode,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { viewModel.cycleTheme() },
                        modifier = Modifier.testTag("theme_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Cycle themes",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // ================== STATE DRIVEN SCREEN RENDERING ==================
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    slideInHorizontally { width -> width } + fadeIn() togetherWith
                            slideOutHorizontally { width -> -width } + fadeOut()
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "ScreenSwitch"
            ) { screen ->
                when (screen) {
                    // 1. LAUNCH ENTRY SCREEN (Display two large options as requested)
                    "home" -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(bottom = 32.dp)
                        ) {
                             // Discoverable Profile & identity Info
                             item {
                                 val localAvatarEmoji by viewModel.localAvatarEmoji.collectAsState()

                                 GlassCard(
                                     modifier = Modifier.fillMaxWidth(),
                                     cornerRadius = 20.dp
                                 ) {
                                     Row(
                                         modifier = Modifier.fillMaxWidth(),
                                         verticalAlignment = Alignment.CenterVertically,
                                         horizontalArrangement = Arrangement.SpaceBetween
                                     ) {
                                         Row(verticalAlignment = Alignment.CenterVertically) {
                                             Box(
                                                 modifier = Modifier
                                                     .size(48.dp)
                                                     .clip(CircleShape)
                                                     .background(
                                                         Brush.linearGradient(
                                                             listOf(NeonCyan.copy(alpha = 0.2f), NeonPurple.copy(alpha = 0.2f))
                                                         )
                                                     )
                                                     .border(
                                                         BorderStroke(1.dp, NeonCyan.copy(alpha = 0.3f)),
                                                         CircleShape
                                                     ),
                                                 contentAlignment = Alignment.Center
                                             ) {
                                                 Text(
                                                     text = if (localProfileImageUri.isNotEmpty()) "" else localAvatarEmoji,
                                                     fontSize = 24.sp
                                                  )
                                                  if (localProfileImageUri.isNotEmpty()) {
                                                      coil.compose.AsyncImage(
                                                          model = localProfileImageUri,
                                                          contentDescription = "User avatar",
                                                          modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                          contentScale = ContentScale.Crop
                                                      )
                                                  }
                                             }
                                             Spacer(modifier = Modifier.width(16.dp))
                                             Column {
                                                 Text(
                                                     "DISCOVERABLE LOCALLY AS",
                                                     fontSize = 9.sp,
                                                     fontWeight = FontWeight.Bold,
                                                     color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                     letterSpacing = 1.5.sp
                                                 )
                                                 Text(
                                                     localName,
                                                     fontSize = 17.sp,
                                                     fontWeight = FontWeight.Black,
                                                     color = MaterialTheme.colorScheme.onSurface
                                                 )
                                             }
                                         }

                                         Button(
                                             onClick = {
                                                 nicknameInput = localName
                                                 showNicknameDialog = true
                                             },
                                             shape = RoundedCornerShape(12.dp),
                                             colors = ButtonDefaults.buttonColors(
                                                 containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                 contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                             ),
                                             contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                             modifier = Modifier.height(36.dp).testTag("rename_button")
                                         ) {
                                             Icon(
                                                 imageVector = Icons.Default.Person,
                                                 contentDescription = "Edit Profile",
                                                 modifier = Modifier.size(14.dp)
                                             )
                                             Spacer(modifier = Modifier.width(6.dp))
                                             Text("Profile", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                         }
                                     }
                                 }
                             }

                            // ================== ULTRA-SPEED SPECS HERO BANNER ==================
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    NeonCyan.copy(alpha = 0.12f),
                                                    NeonPurple.copy(alpha = 0.05f)
                                                )
                                            )
                                        )
                                        .border(
                                            BorderStroke(
                                                1.dp,
                                                Brush.linearGradient(
                                                    listOf(NeonCyan.copy(alpha = 0.35f), AccentTeal.copy(alpha = 0.1f))
                                                )
                                            ),
                                            RoundedCornerShape(20.dp)
                                        )
                                        .padding(18.dp)
                                ) {
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = "Fastest speed",
                                                    tint = NeonCyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "HYPER-SPEED TRANSLATION READY",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = NeonCyan,
                                                    letterSpacing = 1.2.sp
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(NeonPurple.copy(alpha = 0.2f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    "800+ Mbps",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = NeonPurple
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = "🚀 Share with 800+ Mbps Speed",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "The Fastest File Transfer App locally. Completely offline & cross-device, sharing files at speeds much faster than AirDrop or Quick Share without needing any network data.",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            }

                            // LAUNCH LAUNCH EXPERIENCE: DOUBLE MASSIVE OPTIONS (SEND VS RECEIVE)
                            item {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // 📤 SEND FILES OPTION CARD
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(
                                                        IndigoPrimaryDark.copy(alpha = 0.85f),
                                                        SkySecondaryDark.copy(alpha = 0.85f)
                                                    )
                                                )
                                            )
                                            .clickable { viewModel.navigateTo("send") }
                                            .border(
                                                1.dp,
                                                Color.White.copy(alpha = 0.2f),
                                                RoundedCornerShape(24.dp)
                                            )
                                            .padding(24.dp)
                                    ) {
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.White.copy(alpha = 0.15f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Send,
                                                        contentDescription = "Send",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.Share,
                                                    contentDescription = "Go",
                                                    tint = Color.White.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            Text(
                                                "📤 Send Files",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                "Pack files or folders and transmit locally at maximum speeds over 5 GHz and Wi-Fi 6 networks.",
                                                fontSize = 12.sp,
                                                color = Color.White.copy(alpha = 0.85f),
                                                lineHeight = 16.sp
                                            )
                                        }
                                    }

                                    // 📥 RECEIVE FILES OPTION CARD
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(
                                                        Slate800.copy(alpha = 0.9f),
                                                        CarbonLight.copy(alpha = 0.9f)
                                                    )
                                                )
                                            )
                                            .clickable { viewModel.navigateTo("receive") }
                                            .border(
                                                1.dp,
                                                GlassBorder,
                                                RoundedCornerShape(24.dp)
                                            )
                                            .padding(24.dp)
                                    ) {
                                        Column {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(CircleShape)
                                                        .background(SkySecondaryDark.copy(alpha = 0.15f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Receive",
                                                        tint = SkySecondaryDark,
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                }
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Ready signal",
                                                    tint = AccentTeal,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(16.dp))

                                            Text(
                                                "📥 Receive Files",
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Black,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                "Enable high-speed local stream discovery on this device to accept network file transfers with a waiting radar animation.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = 16.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // Collapse Transaction Log List
                            item {
                                GlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showHistoryLogs = !showHistoryLogs }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "SHARED HISTORY",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                letterSpacing = 1.sp
                                            )
                                            Text(
                                                "${logs.size} historic exchanges stored",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        IconButton(onClick = { showHistoryLogs = !showHistoryLogs }) {
                                            Icon(
                                                imageVector = if (showHistoryLogs) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Toggle transaction history",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            if (showHistoryLogs) {
                                item {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { viewModel.setSearchQuery(it) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("search_history_input"),
                                        placeholder = {
                                            Text(
                                                "Search logs by filename or peer...",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Search icon",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = NeonCyan,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }

                                // Sent / Received Tab Selectors
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // Received Tab Button
                                        Button(
                                            onClick = { historyTabSelection = "RECEIVED" },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (historyTabSelection == "RECEIVED") {
                                                    NeonCyan.copy(alpha = 0.25f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                                },
                                                contentColor = if (historyTabSelection == "RECEIVED") {
                                                    NeonCyan
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).border(
                                                width = 1.dp,
                                                color = if (historyTabSelection == "RECEIVED") NeonCyan.copy(alpha = 0.4f) else Color.Transparent,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Received list",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                "Received (${receivedLogs.size})",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        // Sent Tab Button
                                        Button(
                                            onClick = { historyTabSelection = "SENT" },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (historyTabSelection == "SENT") {
                                                    NeonPurple.copy(alpha = 0.25f)
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                                },
                                                contentColor = if (historyTabSelection == "SENT") {
                                                    NeonPurple
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f).border(
                                                width = 1.dp,
                                                color = if (historyTabSelection == "SENT") NeonPurple.copy(alpha = 0.4f) else Color.Transparent,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Send,
                                                contentDescription = "Sent list",
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                "Sent (${sentLogs.size})",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                val activeLogs = if (historyTabSelection == "RECEIVED") receivedLogs else sentLogs

                                if (activeLogs.isEmpty()) {
                                    item {
                                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = if (historyTabSelection == "RECEIVED") "No received file transfers in history." else "No sent file transfers in history.",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                } else {
                                    items(activeLogs) { log ->
                                        val isSend = log.direction == "SEND"
                                        val iconColor = if (isSend) NeonPurple else NeonCyan

                                        val ext = remember(log.fileName) { log.fileName.substringAfterLast('.', "").lowercase() }
                                        val category = remember(ext) {
                                            when (ext) {
                                                "mp4", "mkv", "mov", "avi", "webm", "3gp", "flv" -> "videos"
                                                "mp3", "wav", "m4a", "flac", "ogg", "aac" -> "audio"
                                                "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "images"
                                                "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf", "odt", "epub" -> "document"
                                                "apk" -> "apks"
                                                else -> "others"
                                            }
                                        }
                                        val localFile = remember(category, log.fileName) {
                                            java.io.File(
                                                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                                                "SwiftDrop/$category/${log.fileName}"
                                            )
                                        }
                                        val fileExists = remember(localFile) { localFile.exists() }

                                        GlassCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = fileExists) {
                                                    try {
                                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                                            context,
                                                            "${context.packageName}.fileprovider",
                                                            localFile
                                                        )
                                                        val mime = context.contentResolver.getType(uri) ?: when (ext) {
                                                            "mp4", "mkv", "mov", "avi", "webm", "3gp", "flv" -> "video/*"
                                                            "mp3", "wav", "m4a", "flac", "ogg", "aac" -> "audio/*"
                                                            "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "image/*"
                                                            "pdf" -> "application/pdf"
                                                            "doc", "docx" -> "application/msword"
                                                            "xls", "xlsx" -> "application/vnd.ms-excel"
                                                            "ppt", "pptx" -> "application/vnd.ms-powerpoint"
                                                            "txt", "rtf" -> "text/plain"
                                                            "apk" -> "application/vnd.android.package-archive"
                                                            else -> "*/*"
                                                        }
                                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                            setDataAndType(uri, mime)
                                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        context.startActivity(intent)
                                                    } catch (e: Exception) {
                                                        android.widget.Toast.makeText(context, "Cannot open file: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(iconColor.copy(alpha = 0.12f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isSend) Icons.Default.Send else Icons.Default.PlayArrow,
                                                            contentDescription = log.direction,
                                                            tint = iconColor,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.width(12.dp))

                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            log.fileName,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            "${if (isSend) "To" else "From"} ${log.peerName} • ${dateFormat.format(Date(log.timestamp))}",
                                                            fontSize = 10.sp,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (fileExists) {
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Icon(
                                                                    imageVector = Icons.Default.CheckCircle,
                                                                    contentDescription = "Saved locally",
                                                                    tint = AccentTeal,
                                                                    modifier = Modifier.size(11.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    text = "In Download/SwiftDrop/$category (Tap to Open)",
                                                                    fontSize = 9.sp,
                                                                    color = AccentTeal,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text(
                                                            formatFileSize(log.fileSize),
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Black,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(4.dp))
                                                                .background(AccentTeal.copy(alpha = 0.1f))
                                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(
                                                                "${String.format("%.1f", log.averageSpeedMbps)} Mbps",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = AccentTeal
                                                            )
                                                        }
                                                    }

                                                    if (!isSend) {
                                                        IconButton(
                                                            onClick = {
                                                                viewModel.deleteReceivedFileAndLog(log)
                                                            },
                                                            modifier = Modifier
                                                                .size(36.dp)
                                                                .clip(CircleShape)
                                                                .background(AccentRose.copy(alpha = 0.12f))
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Delete,
                                                                contentDescription = "Delete File from Device",
                                                                tint = AccentRose,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Button(
                                            onClick = { viewModel.clearHistory() },
                                            colors = ButtonDefaults.buttonColors(containerColor = AccentRose.copy(alpha = 0.15f), contentColor = AccentRose),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("clear_history_button"),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(vertical = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Clear logs",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Wipe Log History", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. SEND MODE DEVICE DISCOVERY & FILE LOAD
                    "send" -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(bottom = 32.dp)
                        ) {
                            // PAYLOAD FILE LOAD SECTION
                            item {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 20.dp
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            "SELECTED TRANSMISSION PAYLOAD",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            letterSpacing = 1.sp
                                        )

                                        Spacer(modifier = Modifier.height(12.dp))

                                        if (selectedFileName.isEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    "No payload loaded.",
                                                    fontSize = 14.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )

                                                Button(
                                                    onClick = { fileLauncher.launch("*/*") },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                                    modifier = Modifier.testTag("select_file_main")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Add,
                                                        contentDescription = "Select Payload",
                                                        tint = Color.Black,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Select File", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                                }
                                            }


                                        } else {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(AccentTeal.copy(alpha = 0.15f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Check,
                                                                contentDescription = "Ready payload",
                                                                tint = AccentTeal,
                                                                modifier = Modifier.size(20.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                selectedFileName,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                formatFileSize(selectedFileSize),
                                                                fontSize = 11.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }

                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        IconButton(
                                                            onClick = { fileLauncher.launch("*/*") },
                                                            modifier = Modifier.testTag("add_more_files_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Add,
                                                                contentDescription = "Add files",
                                                                tint = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = { viewModel.clearSelectedFiles() },
                                                            modifier = Modifier.testTag("clear_files_button")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = "Clear selected files",
                                                                tint = AccentRose
                                                            )
                                                        }
                                                    }
                                                }

                                                if (selectedFiles.size > 1) {
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                                    Spacer(modifier = Modifier.height(8.dp))

                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(max = 160.dp)
                                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                                            .verticalScroll(rememberScrollState())
                                                            .padding(8.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        selectedFiles.forEach { file ->
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier.weight(1f),
                                                                    verticalAlignment = Alignment.CenterVertically
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.List,
                                                                        contentDescription = "File item",
                                                                        tint = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                    Spacer(modifier = Modifier.width(8.dp))
                                                                    Column(modifier = Modifier.weight(1f)) {
                                                                        Text(
                                                                            file.name,
                                                                            fontSize = 12.sp,
                                                                            color = MaterialTheme.colorScheme.onSurface,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                        Text(
                                                                            formatFileSize(file.size),
                                                                            fontSize = 10.sp,
                                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                        )
                                                                    }
                                                                }
                                                                IconButton(
                                                                    onClick = { viewModel.removeSelectedFile(file) },
                                                                    modifier = Modifier.size(24.dp)
                                                                ) {
                                                                    Icon(
                                                                        imageVector = Icons.Default.Delete,
                                                                        contentDescription = "Remove file",
                                                                        tint = AccentRose,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }



                            // ACTIVE DISCOVERY SECTION
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "RECIPROCABLE PEERS",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            letterSpacing = 1.5.sp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(NeonCyan)
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.refreshDiscovery() },
                                        modifier = Modifier.size(24.dp).testTag("refresh_discovery_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Refresh peer discovery",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (peerDevices.isEmpty()) {
                                item {
                                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(24.dp),
                                                strokeWidth = 2.dp,
                                                color = NeonCyan
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                "Scanning for local devices on this Wi-Fi network using multicast standard (NSD).\nMake sure other devices also run SwiftDrop.",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center,
                                                lineHeight = 15.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(peerDevices) { peer ->
                                    GlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.initiateTransfer(peer)
                                            }
                                            .testTag("peer_item_${peer.name.replace(" ", "_")}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(42.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            Brush.linearGradient(
                                                                colors = listOf(NeonCyan, NeonPurple)
                                                            )
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val initials = peer.name.split(" ").map { it.take(1) }.joinToString("").take(2)
                                                    Text(
                                                        initials,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color.Black
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(14.dp))

                                                Column {
                                                    Text(
                                                        peer.name,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        "Connection: Excellent (5 GHz) • Max 1200 Mbps",
                                                        fontSize = 11.sp,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            IconButton(
                                                onClick = { viewModel.toggleFavorite(peer) }
                                            ) {
                                                Icon(
                                                    imageVector = if (peer.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                                    contentDescription = "Pin Favorite Peer",
                                                    tint = if (peer.isFavorite) NeonPink else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. RECEIVE MODE waiting RADAR SCREEN
                    "receive" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "RECIPROCATION MODE ACTIVE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary,
                                letterSpacing = 2.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Broadcasting presence locally across network...",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(48.dp))

                            // Concentric Live pulsing radar animation
                            Box(
                                modifier = Modifier
                                    .size(260.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                NetworkRadarRipple(modifier = Modifier.fillMaxSize())

                                // High-tech central node
                                Box(
                                    modifier = Modifier
                                        .size(80.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(NeonCyan, Color.Transparent)
                                            )
                                        )
                                        .border(2.dp, NeonCyan, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Radar receiving active",
                                        tint = Color.White,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(48.dp))

                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    Text(
                                        "DISCOVERABLE NAME",
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        localName,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    
                                    val currentAvatarEmoji by viewModel.localAvatarEmoji.collectAsState()
                                    val currentProfileImageUri by viewModel.localProfileImageUri.collectAsState()

                                    Spacer(modifier = Modifier.height(16.dp))

                                    Box(
                                        modifier = Modifier
                                            .size(120.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(NeonCyan.copy(alpha = 0.2f), NeonPurple.copy(alpha = 0.2f))
                                                )
                                            )
                                            .border(
                                                BorderStroke(3.dp, Brush.linearGradient(listOf(NeonCyan, NeonPurple))),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (currentProfileImageUri.isNotEmpty()) "" else currentAvatarEmoji,
                                            fontSize = 54.sp
                                        )
                                        if (currentProfileImageUri.isNotEmpty()) {
                                            coil.compose.AsyncImage(
                                                model = currentProfileImageUri,
                                                contentDescription = "Receiver avatar",
                                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                    }
                                    
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        "Waiting for coupling package handshakes on local socket connection...",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))


                                }
                            }
                        }
                    }
                }
            }
        }

        // ================== 4. HIGH PERFORMANCE TRANSMISSION HUD OVERLAY ==================
        if (sessionState.status !is TransferStatus.Idle) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .clickable(enabled = false) {}, // Scrim protection blocker
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .padding(16.dp),
                    cornerRadius = 24.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "SWIFT TRANSMISSION GAUGE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                            letterSpacing = 1.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Dynamic gauge percentage circular indicator
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(130.dp)
                        ) {
                            CircularProgressIndicator(
                                progress = { sessionState.progress },
                                modifier = Modifier.size(120.dp),
                                color = NeonCyan,
                                strokeWidth = 6.dp,
                                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                            )

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    String.format("%.0f%%", sessionState.progress * 100),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    letterSpacing = (-1).sp
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(NeonCyan)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "${String.format("%.1f", sessionState.currentSpeedMbps)} Mbps",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeonCyan
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            sessionState.fileName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "Volume: ${formatFileSize(sessionState.bytesTransferred)} / ${formatFileSize(sessionState.fileSize)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (sessionState.lastSpeeds.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            SpeedWaveGraph(
                                speeds = sessionState.lastSpeeds,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(70.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        Spacer(modifier = Modifier.height(14.dp))

                        // ACTIVE SESSION FLOW STATE CONTROLLERS
                        when (val status = sessionState.status) {
                            is TransferStatus.RequestingApproval -> {
                                if (!status.isSender) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "Coupling check from ${status.peerName}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Button(
                                                onClick = { viewModel.rejectIncoming() },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                                modifier = Modifier.weight(1f).testTag("decline_button"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Decline", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                                            }

                                            Button(
                                                onClick = { viewModel.acceptIncoming() },
                                                colors = ButtonDefaults.buttonColors(containerColor = AccentTeal),
                                                modifier = Modifier.weight(1f).testTag("approve_button"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Approve", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                            }
                                        }
                                    }
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NeonCyan)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            "Coupling handshake...",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            is TransferStatus.Transferring -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "Transmitting packages cleanly...",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = { viewModel.resetSession() },
                                        colors = ButtonDefaults.buttonColors(containerColor = AccentRose),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Cancel stream", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            is TransferStatus.Completed -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Success check",
                                        tint = AccentTeal,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        status.message,
                                        fontSize = 12.sp,
                                        color = AccentTeal,
                                        textAlign = TextAlign.Center,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { viewModel.resetSession() },
                                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("done_button")
                                    ) {
                                        Text("Done", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }

                            is TransferStatus.Failed -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Failed transaction Indicator",
                                        tint = AccentRose,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        status.error,
                                        fontSize = 11.sp,
                                        color = AccentRose,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { viewModel.resetSession() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Dismiss", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            else -> {}
                        }
                    }
                }
            }
        }
    }

    // ================== DISCOVERABLE IDENTITY NICKNAME MODAL DIALOG ==================
    if (showNicknameDialog) {
        Dialog(onDismissRequest = { showNicknameDialog = false }) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                cornerRadius = 24.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                     Text(
                        "EDIT PROFILE",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Dynamic Avatar Picker
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(NeonCyan.copy(alpha = 0.2f), NeonPurple.copy(alpha = 0.2f))
                                )
                            )
                            .border(BorderStroke(2.dp, NeonCyan.copy(alpha = 0.5f)), CircleShape)
                            .clickable { avatarPickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (localProfileImageUri.isNotEmpty()) {
                            coil.compose.AsyncImage(
                                model = localProfileImageUri,
                                contentDescription = "Custom DP",
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            val localAvatarEmoji by viewModel.localAvatarEmoji.collectAsState()
                            Text(
                                text = localAvatarEmoji,
                                fontSize = 40.sp
                            )
                        }

                        // Little edit icon overlay at bottom-right corner of the avatar
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Profile Pic",
                                tint = Color.Black,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Button to chose from gallery explicitly
                    TextButton(
                        onClick = { avatarPickerLauncher.launch("image/*") }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = NeonCyan
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Choose from Gallery",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "OR SELECT EMOJI AVATAR",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 16.dp)
                    ) {
                        val currentAvatarEmoji by viewModel.localAvatarEmoji.collectAsState()
                        listOf("⚡", "🦊", "🚀", "🛸", "🍩", "🧩", "🎮").forEach { emoji ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (currentAvatarEmoji == emoji && localProfileImageUri.isEmpty()) {
                                            NeonCyan.copy(alpha = 0.3f)
                                        } else {
                                            Color.White.copy(alpha = 0.05f)
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (currentAvatarEmoji == emoji && localProfileImageUri.isEmpty()) NeonCyan else Color.Transparent,
                                        CircleShape
                                    )
                                    .clickable {
                                        viewModel.updateLocalProfileImageUri("") // clear gallery image to set emoji
                                        viewModel.updateLocalAvatarEmoji(emoji)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, fontSize = 20.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "DISPLAY NICKNAME",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = nicknameInput,
                        onValueChange = { nicknameInput = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nickname_input_field"),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { showNicknameDialog = false },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                if (nicknameInput.trim().isNotEmpty()) {
                                    viewModel.updateLocalDeviceName(nicknameInput.trim())
                                }
                                showNicknameDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("save_nickname_button")
                        ) {
                            Text("Save", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // ================== MANUAL IP CONNECTION DIALOG ==================
        if (showIpDialog) {
            AlertDialog(
                onDismissRequest = { showIpDialog = false },
                title = { Text("Connect via IP Address", fontSize = 16.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface) },
                text = {
                    Column {
                        Text(
                            "If multicast discovery/NSD is restricted on your current network, enter the Receiver's IP Address as listed on their Receive screen.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = manualIpInput,
                            onValueChange = { input ->
                                // Filter characters to numbers, dots and colon for direct IP structure
                                manualIpInput = input.filter { it.isDigit() || it == '.' || it == ':' }
                            },
                            label = { Text("Receiver IP") },
                            placeholder = { Text("e.g. 192.168.1.10") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_ip_input_field"),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Done
                            )
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (manualIpInput.trim().isNotEmpty()) {
                                viewModel.connectWithQrPayload(manualIpInput.trim())
                                showIpDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("confirm_ip_button")
                    ) {
                        Text("Connect", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showIpDialog = false }) {
                        Text("Cancel", color = MaterialTheme.colorScheme.primary)
                    }
                },
                shape = RoundedCornerShape(24.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        // ================== HIGH SPEED CAMERA QR SCANNER VIEW ==================
        if (showQrScanner) {
            QrScannerDialog(
                onDismissRequest = { showQrScanner = false },
                onQrScanned = { payload ->
                    viewModel.connectWithQrPayload(payload)
                    showQrScanner = false
                }
            )
        }
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = listOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    return String.format(Locale.US, "%.2f %s", bytes / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
}

@Composable
fun QrScannerDialog(
    onDismissRequest: () -> Unit,
    onQrScanned: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    // Request camera permission dynamically
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(android.Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.9f)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SCAN CONNECTION QR",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 1.sp
                    )
                    
                    IconButton(
                        onClick = onDismissRequest,
                        modifier = Modifier.background(Color.White.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close scanner",
                            tint = Color.White
                        )
                    }
                }

                if (hasCameraPermission) {
                    Box(
                        modifier = Modifier
                            .size(280.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .border(3.dp, NeonCyan, RoundedCornerShape(24.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }

                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().apply {
                                        surfaceProvider = previewView.surfaceProvider
                                    }

                                    val imageAnalysis = ImageAnalysis.Builder()
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()

                                    val qrReader = MultiFormatReader().apply {
                                        val hints = java.util.EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                                            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
                                        }
                                        setHints(hints)
                                    }

                                    var isScanningActive = true
                                    imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                                        if (isScanningActive) {
                                            val buffer = imageProxy.planes[0].buffer
                                            val bytes = ByteArray(buffer.remaining())
                                            buffer.get(bytes)
                                            
                                            val source = PlanarYUVLuminanceSource(
                                                bytes,
                                                imageProxy.width,
                                                imageProxy.height,
                                                0, 0,
                                                imageProxy.width,
                                                imageProxy.height,
                                                false
                                            )
                                            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
                                            try {
                                                val result = qrReader.decodeWithState(binaryBitmap)
                                                val text = result.text
                                                if (text != null && text.isNotEmpty()) {
                                                    isScanningActive = false
                                                    onQrScanned(text)
                                                }
                                            } catch (_: Exception) {
                                                // QR not decoded in this frame
                                            } finally {
                                                qrReader.reset()
                                            }
                                        }
                                        imageProxy.close()
                                    }

                                    try {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageAnalysis
                                        )
                                    } catch (e: Exception) {
                                        Log.e("QrScanner", "Camera pairing failed", e)
                                    }
                                }, ContextCompat.getMainExecutor(ctx))

                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Cool animated holographic scanner line!
                        val infiniteTransition = rememberInfiniteTransition(label = "laser")
                        val animatedLaserProg by infiniteTransition.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(2200, easing = LinearEasing),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "laser_pos"
                        )
                        
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .offset(y = (-140.dp + (280.dp * animatedLaserProg)))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, NeonCyan, Color.Transparent)
                                    )
                                )
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        "Align the peer QR Code in the framed bounding-box.",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                } else {
                    // Fallback block if permission has not been granted yet
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Permission Issue",
                        tint = AccentRose,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Camera authorization is required to scan QR codes and discover peers.",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Button(
                        onClick = { permissionLauncher.launch(android.Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
                    ) {
                        Text("Grant Camera Permission", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
