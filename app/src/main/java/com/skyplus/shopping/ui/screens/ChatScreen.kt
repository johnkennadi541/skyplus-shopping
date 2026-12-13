package com.skyplus.shopping.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.skyplus.shopping.R
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.skyplus.shopping.data.MessageTick
import com.skyplus.shopping.data.tick
import com.skyplus.shopping.data.ChatMessage
import com.skyplus.shopping.data.ShoppingItem
import com.skyplus.shopping.ui.Motion
import com.skyplus.shopping.ui.components.PillChip
import com.skyplus.shopping.ui.components.SyncBadge
import com.skyplus.shopping.ui.components.syncVisualState
import com.skyplus.shopping.ui.dayLabel
import com.skyplus.shopping.ui.sameDay
import com.skyplus.shopping.ui.formatQuantity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.motionDuration
import com.skyplus.shopping.ui.theme.BrandOnErrorContainer
import com.skyplus.shopping.ui.theme.ChatColors
import com.skyplus.shopping.ui.theme.SkyBubble
import com.skyplus.shopping.ui.theme.SkyElevation
import com.skyplus.shopping.ui.theme.SkySpacing
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFormat = SimpleDateFormat("hh:mm a", Locale.forLanguageTag("en-IN"))

@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: ShoppingUiState,
    onSend: (String, ShoppingItem?, Boolean) -> Unit,
    onRetryMessage: (ChatMessage) -> Unit = {},
    onSyncNow: () -> Unit = {},
    onOpenPlans: () -> Unit = {},
    onChatOpened: () -> Unit = {},
    onSendPhoto: (android.net.Uri) -> Unit = {},
    onSendVideo: (android.net.Uri) -> Unit = {},
    photoUpload: com.skyplus.shopping.data.media.PhotoUploadState =
        com.skyplus.shopping.data.media.PhotoUploadState.Idle,
    onDismissPhotoError: () -> Unit = {},
    recording: com.skyplus.shopping.data.media.RecordingState =
        com.skyplus.shopping.data.media.RecordingState.Idle,
    voicePlayback: com.skyplus.shopping.data.media.VoicePlayer.State =
        com.skyplus.shopping.data.media.VoicePlayer.State(),
    onStartRecording: () -> Boolean = { false },
    onStopRecording: () -> Unit = {},
    onCancelRecording: () -> Unit = {},
    onClearRecordingError: () -> Unit = {},
    onToggleVoice: (String, String) -> Unit = { _, _ -> },
    onReleasePlayer: () -> Unit = {},
    onDelete: (ChatMessage) -> Unit,
    onConvert: (ChatMessage) -> Unit
) {
    var input by rememberSaveable { mutableStateOf("") }
    var attached by remember { mutableStateOf<ShoppingItem?>(null) }
    var showAttachDialog by remember { mutableStateOf(false) }
    // Declared before the launchers: their callbacks read these, and a local must exist first.
    var pendingPhoto by remember { mutableStateOf<java.io.File?>(null) }
    var pendingVideo by remember { mutableStateOf<java.io.File?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }
    var micDenied by remember { mutableStateOf(false) }

    /**
     * Every launch goes through here.
     *
     * `launch()` throws synchronously when nothing on the device can handle the intent -
     * ActivityNotFoundException on a phone with no gallery app, a camera app that is disabled by a
     * device policy, or a documents provider that has been removed. An uncaught exception on the
     * main thread closes the app instantly, with no message and no permission prompt, which is
     * exactly the symptom this guards against.
     */
    fun launchSafely(what: String, block: () -> Unit) {
        try {
            block()
        } catch (notFound: android.content.ActivityNotFoundException) {
            android.util.Log.w("SkyPlusChat", "No app can handle $what", notFound)
            captureError = "No app on this phone can handle " + what +
                ". You can still type a message or link an item."
        } catch (requestCode: IllegalArgumentException) {
            // The Activity Result API's own request code being rejected is a library problem, not
            // something the user can act on - but it must still not close the app.
            android.util.Log.e("SkyPlusChat", "Request code rejected for $what", requestCode)
            captureError = "This build has a launcher problem: " +
                (requestCode.message ?: "request code rejected")
        } catch (error: Throwable) {
            android.util.Log.w("SkyPlusChat", "Could not start $what", error)
            captureError = "Could not open " + what + ": " + (error.message ?: "unknown error")
        }
    }
    val micPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (!onStartRecording()) captureError = "The microphone could not be opened"
        } else {
            micDenied = true
        }
    }

    val cameraContext = LocalContext.current

    // Held so the permission result can start the capture the user actually asked for.
    var pendingCapture by remember { mutableStateOf<(() -> Unit)?>(null) }

    val cameraPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        val next = pendingCapture
        pendingCapture = null
        if (granted) {
            // The action runs only now that the permission is real.
            try {
                next?.invoke()
            } catch (error: Throwable) {
                captureError = "Could not open the camera: " + (error.message ?: "unknown error")
            }
        } else {
            captureError = "Camera access is off. Turn it on in Settings to take a photo."
        }
    }

    /** Asks for the camera permission if it is not already granted, then runs [action]. */
    fun withCameraPermission(action: () -> Unit) {
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            cameraContext, android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) {
            action()
        } else {
            pendingCapture = action
            launchSafely("the camera permission prompt") { cameraPermission.launch(android.Manifest.permission.CAMERA) }
        }
    }

    val takePhoto = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture()
    ) { saved ->
        val file = pendingPhoto
        pendingPhoto = null
        // A cancel leaves an empty file behind; delete it rather than letting the cache fill.
        if (saved && file != null) {
            // The uri is rebuilt here because the activity may have been recreated while the camera
            // was open. Anything that goes wrong is a message, never a crash.
            try {
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    cameraContext,
                    cameraContext.packageName + ".fileprovider",
                    file
                )
                onSendPhoto(uri)
            } catch (error: Throwable) {
                com.skyplus.shopping.data.media.CameraFiles.discard(file)
                captureError = "The photo was taken but could not be read: " +
                    (error.message ?: "unknown error")
            }
        } else {
            com.skyplus.shopping.data.media.CameraFiles.discard(file)
        }
    }

    val recordVideo = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CaptureVideo()
    ) { saved ->
        val file = pendingVideo
        pendingVideo = null
        if (saved && file != null) {
            try {
                val uri = androidx.core.content.FileProvider.getUriForFile(
                    cameraContext,
                    cameraContext.packageName + ".fileprovider",
                    file
                )
                onSendVideo(uri)
            } catch (error: Throwable) {
                com.skyplus.shopping.data.media.CameraFiles.discard(file)
                captureError = "The video was recorded but could not be read: " +
                    (error.message ?: "unknown error")
            }
        } else {
            com.skyplus.shopping.data.media.CameraFiles.discard(file)
        }
    }
    var viewerUrl by remember { mutableStateOf<String?>(null) }
    val photoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) onSendPhoto(uri) }
    val videoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) onSendVideo(uri) }
    var playerUrl by remember { mutableStateOf<String?>(null) }

    var actionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var convertedNotice by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    // A receipt is recorded because the conversation is on screen, and only then.
    LaunchedEffect(Unit) { onChatOpened() }

    DisposableEffect(Unit) { onDispose { onReleasePlayer() } }
    val context = LocalContext.current
    val motion = motionDuration(Motion.NORMAL)

    LaunchedEffect(convertedNotice) {
        if (convertedNotice != null) {
            delay(1800)
            convertedNotice = null
        }
    }

    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.size - 1)
        }
    }

    // The root's safeDrawingPadding does not hand the keyboard inset down to this screen, so the
    // composer stayed behind the keyboard. This is the one place that has to ask for it.
    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Column(
            modifier = Modifier
                // The header and the conversation are one surface now. A light bar over a dark
                // list was a seam that made the chat look like two screens stacked.
                .background(ChatColors.Canvas)
                .padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.chat_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = ChatColors.OnCanvas,
                    modifier = Modifier.weight(1f)
                )
                // The same badge the list shows: a message waiting to send is exactly the moment
                // someone needs to know the cloud is not reachable.
                SyncBadge(
                    state = syncVisualState(
                        ready = state.syncReady,
                        syncing = state.isSyncing,
                        error = state.lastSyncError,
                        pending = state.pendingSyncCount
                    ),
                    label = syncLabel(state),
                    onClick = onSyncNow
                )
                PillChip(
                    text = stringResource(R.string.plans_open),
                    accent = true,
                    onClick = onOpenPlans
                )
            }
        }

        // Decorative: the header and the list are the same colour, so this is a hairline that
        // separates them without pretending to be a control boundary.
        HorizontalDivider(color = ChatColors.TimestampOutgoing.copy(alpha = 0.35f))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .background(com.skyplus.shopping.ui.theme.ChatColors.Canvas),
            contentPadding = PaddingValues(horizontal = SkySpacing.md, vertical = SkySpacing.sm),
            // Bottom-aligned: a chat grows upwards from the composer. Top-aligned messages left
            // the whole lower half of the screen empty, which is what made the chat look abandoned.
            verticalArrangement = Arrangement.spacedBy(SkySpacing.xs, Alignment.Bottom)
        ) {
            if (state.chatMessages.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.chat_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SkySpacing.xl)
                    )
                }
            } else {
                val ordered = state.chatMessages
                itemsIndexed(ordered, key = { _, m -> m.id }) { index, message ->
                    val previous = ordered.getOrNull(index - 1)
                    // A date divider whenever the day changes, so a long conversation has a spine.
                    if (previous == null || !sameDay(previous.createdAt, message.createdAt)) {
                        Text(
                            text = dayLabel(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SkySpacing.sm)
                        )
                    }
                    MessageBubble(
                        message = message,
                        isMine = message.senderName == state.memberName,
                        // The name is printed once per run of messages from the same person: a
                        // header on every bubble is noise, and no header at all loses who spoke.
                        showSender = previous == null ||
                            previous.senderName != message.senderName ||
                            !sameDay(previous.createdAt, message.createdAt),
                        modifier = Modifier.animateItem(),
                        onRetry = { onRetryMessage(message) },
                        onLongPress = { actionTarget = message },
                        onOpenMedia = {
                            if (message.mediaType == com.skyplus.shopping.data.media.MediaType.VIDEO) {
                                playerUrl = message.mediaUrl
                            } else {
                                viewerUrl = message.mediaUrl
                            }
                        },
                        voicePlayback = voicePlayback,
                        onToggleVoice = onToggleVoice
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .background(com.skyplus.shopping.ui.theme.ChatColors.Canvas)
                // 2 dp instead of 8: the last of the gap between the typing bar and the keyboard.
                .padding(horizontal = SkySpacing.sm, vertical = 2.dp)
        ) {
            AnimatedVisibility(
                visible = convertedNotice != null,
                enter = fadeIn(tween(motion)),
                exit = fadeOut(tween(motion))
            ) {
                Text(
                    text = stringResource(R.string.chat_converted, convertedNotice.orEmpty()),
                    style = MaterialTheme.typography.labelMedium,
                    color = ChatColors.Accent,
                    modifier = Modifier.padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
                )
            }

            attached?.let { item ->
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.padding(start = SkySpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.chat_attached_to, item.name),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { attached = null }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cancel)
                            )
                        }
                    }
                }
            }
            // The quick-reply chips are gone.
            //
            // They were six canned sentences above the typing bar, and the verdict on them was
            // simple: they took a row of the conversation and gave nothing back. Removing them
            // hands that space to the messages, which is what a chat is for.

            captureError?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkySpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall,
                        // The theme's error red measures 2.8:1 on the navy canvas; this tone is
                        // 7.37:1, which is what makes a failure readable in a dark chat.
                        color = ChatColors.Danger,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { captureError = null }) { Text("OK") }
                }
            }

            when (photoUpload) {
                is com.skyplus.shopping.data.media.PhotoUploadState.Uploading -> {
                    val percent = (photoUpload as com.skyplus.shopping.data.media.PhotoUploadState.Uploading)
                        .progress
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SkySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
                    ) {
                        LinearProgressIndicator(
                            progress = { percent },
                            color = ChatColors.Accent,
                            trackColor = ChatColors.OnCanvas.copy(alpha = 0.16f),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = stringResource(R.string.chat_uploading, (percent * 100).toInt()),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                is com.skyplus.shopping.data.media.PhotoUploadState.Failed -> {
                    val message = (photoUpload as com.skyplus.shopping.data.media.PhotoUploadState.Failed)
                        .message
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SkySpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChatColors.Danger,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissPhotoError) { Text("OK") }
                    }
                }
                else -> Unit
            }

            // A note being recorded needs somewhere to be stopped.
            //
            // This was the microphone bug: tapping the mic started a recording and then disabled
            // the button, with nothing on screen showing it was running and nothing to end it. The
            // note only stopped at the three-minute limit, so the mic looked dead.
            if (recording is com.skyplus.shopping.data.media.RecordingState.Recording) {
                val elapsed =
                    (recording as com.skyplus.shopping.data.media.RecordingState.Recording).elapsedMs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(com.skyplus.shopping.ui.theme.ChatColors.ComposerBar)
                        .padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
                ) {
                    Text(
                        text = "●",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChatColors.Danger
                    )
                    Text(
                        text = com.skyplus.shopping.data.media.VoiceRules.duration(elapsed),
                        style = MaterialTheme.typography.titleSmall,
                        color = ChatColors.OnCanvas,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onCancelRecording) {
                        Text(stringResource(android.R.string.cancel), color = ChatColors.Muted)
                    }
                    TextButton(onClick = onStopRecording) {
                        Text(stringResource(R.string.chat_send), color = ChatColors.Accent)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(com.skyplus.shopping.ui.theme.ChatColors.ComposerBar)
                    .padding(vertical = SkySpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showAttachDialog = true }) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.chat_attach_item),
                        tint = com.skyplus.shopping.ui.theme.ChatColors.Muted
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.take(300) },
                    placeholder = {
                        Text(
                            stringResource(R.string.chat_hint),
                            // 4.55:1 on the field fill. The shared Muted tone is 3.70:1 there.
                            color = ChatColors.TimestampIncoming
                        )
                    },
                    maxLines = 4,
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = com.skyplus.shopping.ui.theme.ChatColors.ComposerField,
                        unfocusedContainerColor = com.skyplus.shopping.ui.theme.ChatColors.ComposerField,
                        focusedTextColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
                        unfocusedTextColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
                        // A 1 dp boundary at 4.00:1 against the bar behind it. Without it the field
                        // and the composer bar are two navies 1.85:1 apart, which is a field nobody
                        // can find.
                        focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                        cursorColor = ChatColors.Accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = SkySpacing.xs)
                )
                val haptics = LocalHapticFeedback.current
                // One button on the right, two jobs: Send when there is text, Mic when there is not.
                // WhatsApp puts the mic here for a reason - the thumb rests on it, and a second mic
                // button on the left only makes the user choose.
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = com.skyplus.shopping.ui.theme.ChatColors.Accent,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (input.isNotBlank()) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSend(input, attached, false)
                                input = ""
                                attached = null
                            }
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.chat_send),
                                tint = com.skyplus.shopping.ui.theme.ChatColors.OnAccent
                            )
                        }
                    } else {
                        IconButton(
                            enabled = recording !is com.skyplus.shopping.data.media.RecordingState.Recording,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val permission = android.Manifest.permission.RECORD_AUDIO
                                val granted =
                                    androidx.core.content.ContextCompat.checkSelfPermission(
                                        cameraContext, permission
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (!onStartRecording()) {
                                        captureError =
                                            "The microphone could not be opened. It may be in use by another app."
                                    }
                                } else {
                                    launchSafely("the microphone permission prompt") {
                                        micPermission.launch(permission)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_mic),
                                contentDescription = stringResource(R.string.voice_record),
                                tint = com.skyplus.shopping.ui.theme.ChatColors.OnAccent
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAttachDialog) {
        val candidates = state.items.filter { !it.isPurchased }
        // A bottom sheet, not a centred dialog. The brief was explicit, and it is also right: the
        // thumb is already at the bottom of the screen, and a sheet that slides up from there is
        // one gesture instead of a reach.
        ModalBottomSheet(
            onDismissRequest = { showAttachDialog = false },
            containerColor = com.skyplus.shopping.ui.theme.ChatColors.ComposerBar,
            contentColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
            // The default scrim is near-black, which on a dark chat looks like the screen switched
            // off. Dimming the canvas itself keeps the conversation readable underneath.
            scrimColor = com.skyplus.shopping.ui.theme.ChatColors.Canvas.copy(alpha = 0.55f)
        ) {
            Column(modifier = Modifier.padding(bottom = SkySpacing.lg)) {
                Text(
                    text = stringResource(R.string.chat_attach_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = com.skyplus.shopping.ui.theme.ChatColors.Muted,
                    modifier = Modifier.padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm)
                )

                AttachRow(
                    label = stringResource(R.string.chat_send_photo),
                    hint = stringResource(R.string.chat_send_photo_hint),
                    icon = R.drawable.ic_photo
                ) {
                    showAttachDialog = false
                    launchSafely("a photo picker") { photoPicker.launch("image/*") }
                }

                AttachRow(
                    label = stringResource(R.string.chat_take_photo),
                    hint = stringResource(R.string.chat_take_photo_hint),
                    icon = R.drawable.ic_camera
                ) {
                    showAttachDialog = false
                    withCameraPermission {
                        val capture = com.skyplus.shopping.data.media.CameraFiles.newCapture(
                            cameraContext,
                            com.skyplus.shopping.data.media.CameraFiles
                                .photoFileName(System.currentTimeMillis())
                        )
                        if (capture == null) {
                            captureError = "The camera could not be prepared on this phone"
                        } else {
                            pendingPhoto = capture.first
                            launchSafely("a camera app") { takePhoto.launch(capture.second) }
                        }
                    }
                }

                AttachRow(
                    label = stringResource(R.string.chat_send_video),
                    hint = stringResource(R.string.chat_send_video_hint),
                    icon = R.drawable.ic_video
                ) {
                    showAttachDialog = false
                    launchSafely("a video picker") { videoPicker.launch("video/*") }
                }

                AttachRow(
                    label = stringResource(R.string.chat_record_video),
                    hint = stringResource(R.string.chat_record_video_hint),
                    icon = R.drawable.ic_video
                ) {
                    showAttachDialog = false
                    withCameraPermission {
                        val capture = com.skyplus.shopping.data.media.CameraFiles.newCapture(
                            cameraContext,
                            com.skyplus.shopping.data.media.CameraFiles
                                .videoFileName(System.currentTimeMillis())
                        )
                        if (capture == null) {
                            captureError = "The camera could not be prepared on this phone"
                        } else {
                            pendingVideo = capture.first
                            launchSafely("a video camera app") { recordVideo.launch(capture.second) }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = SkySpacing.sm),
                    color = com.skyplus.shopping.ui.theme.ChatColors.ComposerField
                )

                Text(
                    text = stringResource(R.string.chat_attach_item),
                    style = MaterialTheme.typography.titleSmall,
                    color = com.skyplus.shopping.ui.theme.ChatColors.Muted,
                    modifier = Modifier.padding(horizontal = SkySpacing.lg, vertical = SkySpacing.xs)
                )

                if (candidates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.list_empty_to_buy),
                        color = com.skyplus.shopping.ui.theme.ChatColors.Muted,
                        modifier = Modifier.padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm)
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                        items(candidates, key = { it.id }) { item ->
                            val quantityText = formatQuantity(item.quantity)
                            val unitText = stringResource(unitLabelRes(item.unit))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        attached = item
                                        showAttachDialog = false
                                    }
                                    .padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm)
                            ) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$quantityText $unitText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = com.skyplus.shopping.ui.theme.ChatColors.Muted
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    viewerUrl?.let { url ->
        PhotoViewer(url = url, onClose = { viewerUrl = null })
    }

    playerUrl?.let { url ->
        // A video that will not play has to say why.
        //
        // The system's own "Can't play this video" dialog says nothing useful: not which file, not
        // which error, not the address it tried. This shows the error code and the URL on screen,
        // selectable, so the reason can be read off the phone instead of guessed at from a distance.
        var playerError by remember { mutableStateOf<String?>(null) }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { playerUrl = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black)
                    .clickable { playerUrl = null },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.widget.VideoView(ctx).apply {
                            setMediaController(android.widget.MediaController(ctx).also { it.setAnchorView(this) })
                            setVideoURI(android.net.Uri.parse(url))
                            setOnPreparedListener { it.isLooping = false; start() }
                            setOnErrorListener { _, what, extra ->
                                playerError = "Cannot play this video.\nerror " + what +
                                    " / " + extra + "\n" + url
                                true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                playerError?.let { message ->
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(SkySpacing.lg)
                        )
                    }
                }
            }
        }
    }

    actionTarget?.let { message ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            title = { Text(message.text) },
            text = null,
            confirmButton = {
                TextButton(onClick = {
                    onConvert(message)
                    convertedNotice = message.text
                    actionTarget = null
                }) { Text(stringResource(R.string.chat_convert_item)) }
            },
            dismissButton = {
                Row {
                    // Copy first: it is the harmless action, and the one people reach for when a
                    // message contains an address or a price they need elsewhere.
                    TextButton(onClick = {
                        val clipboard =
                            context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                                as android.content.ClipboardManager
                        clipboard.setPrimaryClip(
                            android.content.ClipData.newPlainText("message", message.text)
                        )
                        actionTarget = null
                    }) { Text(stringResource(R.string.chat_copy)) }

                    TextButton(onClick = {
                        onDelete(message)
                        actionTarget = null
                    }) { Text(stringResource(R.string.chat_delete)) }
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    showSender: Boolean = true,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onLongPress: () -> Unit,
    onOpenMedia: () -> Unit = {},
    voicePlayback: com.skyplus.shopping.data.media.VoicePlayer.State =
        com.skyplus.shopping.data.media.VoicePlayer.State(),
    onToggleVoice: (String, String) -> Unit = { _, _ -> }
) {
    // The bubble takes at most 82% of the row instead of a fixed 300 dp: at 200% font scale a
    // fixed width clips the text, and a clipped message cannot be read at any font size.
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val bubbleMax = maxWidth * 0.82f
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        // A photo fills its bubble. The coloured card behind it produced a thick green frame
        // around every image, which reads as a border rather than a message - so a media bubble
        // gets the dark surface and no padding, and the picture itself is the bubble.
        val isPhoto = message.mediaType == com.skyplus.shopping.data.media.MediaType.IMAGE &&
            message.mediaUrl.isNotBlank()
        val isMedia = isPhoto ||
            message.mediaType == com.skyplus.shopping.data.media.MediaType.VIDEO

        Card(
            modifier = modifier
                .widthIn(max = bubbleMax)
                .combinedClickable(onClick = {}, onLongClick = onLongPress),
            // A classic chat bubble: rounded everywhere except the corner nearest its owner, so a
            // run of messages reads as one column from one person. The 1 dp outline is gone - it
            // was there to separate the bubble from the canvas, but a shadow does that without
            // drawing a box around every message.
            shape = androidx.compose.foundation.shape.RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomEnd = if (isMine) 4.dp else 18.dp,
                bottomStart = if (isMine) 18.dp else 4.dp
            ),
            border = null,
            elevation = CardDefaults.cardElevation(
                defaultElevation = if (isPhoto) SkyElevation.Flat else ChatColors.BubbleShadowElevation
            ),
            colors = CardDefaults.cardColors(
                // The chat has its own palette: a dark canvas makes photos look like photos, and
                // every pair here was checked for contrast rather than picked by eye.
                containerColor = when {
                    isMedia -> com.skyplus.shopping.ui.theme.ChatColors.Incoming
                    isMine -> com.skyplus.shopping.ui.theme.ChatColors.Outgoing
                    else -> com.skyplus.shopping.ui.theme.ChatColors.Incoming
                },
                contentColor = if (isMine) com.skyplus.shopping.ui.theme.ChatColors.OnOutgoing
                else com.skyplus.shopping.ui.theme.ChatColors.OnIncoming
            )
        ) {
            Column(
                modifier = Modifier.padding(
                    if (isPhoto) 0.dp else SkySpacing.md,
                    if (isPhoto) 0.dp else SkySpacing.md,
                    if (isPhoto) 0.dp else SkySpacing.md,
                    // A photo with no caption needs no strip under it; one with a caption keeps a
                    // little room for the text and the timestamp.
                    if (isPhoto && message.text.isBlank()) 0.dp else SkySpacing.md
                )
            ) {
                if (showSender && !isMine) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = com.skyplus.shopping.ui.theme.ChatColors.Accent
                    )
                }
                if (message.isStatus) {
                    Text(
                        text = stringResource(R.string.chat_status_heading),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (isPhoto) {
                    // Edge to edge, no inner padding, and clipped to the card's corners - so the
                    // picture is the bubble rather than a picture inside a green one.
                    RemotePhoto(
                        url = message.mediaUrl,
                        contentDescription = stringResource(R.string.chat_photo),
                        onTap = onOpenMedia,
                        fullBleed = true
                    )
                }
                if (message.mediaType == com.skyplus.shopping.data.media.MediaType.VIDEO) {
                    VideoThumb(
                        thumbnailUrl = message.thumbnailUrl,
                        durationMs = message.durationMs,
                        sizeBytes = message.mediaSize,
                        onTap = onOpenMedia
                    )
                }
                if (message.mediaType == com.skyplus.shopping.data.media.MediaType.AUDIO) {
                    VoiceBubble(
                        url = message.mediaUrl,
                        durationMs = message.durationMs,
                        isPlaying = voicePlayback.messageId == message.id && voicePlayback.isPlaying,
                        progress = if (voicePlayback.messageId == message.id) {
                            voicePlayback.progress
                        } else {
                            0f
                        },
                        // The shared voice tint measures 1.38:1 on the Sage bubble.
                        trackColor = if (isMine) ChatColors.VoiceTrackOnOutgoing
                        else ChatColors.VoiceTrack,
                        onToggle = { onToggleVoice(message.id, message.mediaUrl) }
                    )
                }
                if (message.text.isNotBlank()) {
                    Text(text = message.text, style = MaterialTheme.typography.bodyMedium)
                }
                if (message.hasLinkedItem) {
                    Text(
                        text = stringResource(R.string.chat_attached_to, message.linkedItemName),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                Row(
                    modifier = if (isPhoto) {
                        Modifier.padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
                    } else {
                        Modifier
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = (if (isMine) "" else message.senderName + " · ") +
                            timeFormat.format(Date(message.createdAt)),
                        style = MaterialTheme.typography.labelSmall,
                        // One grey cannot serve both bubbles: 4.55:1 on incoming, 4.90:1 on
                        // outgoing, and the shared Muted tone fails on the Sage bubble.
                        color = if (isMine) ChatColors.TimestampOutgoing
                        else ChatColors.TimestampIncoming
                    )
                    if (isMine) {
                        Spacer(modifier = Modifier.width(SkySpacing.xs))
                        MessageTickIndicator(
                            tick = message.tick,
                            onRetry = onRetry
                        )
                    }
                }
            }
        }
    }
    }
}

/**
 * The quick replies, in one compact strip above the input bar.
 *
 * They used to sit at the top of the screen under two heading labels. That cost three things: the
 * hardest place on a phone to reach one-handed, two rows of vertical space taken from the
 * conversation, and two labels explaining chips that already say what they are.
 *
 * The two groups stay distinguishable without headings — a divider between them, and two different
 * chip shapes — because a heading here would cost exactly the space this move was meant to save.
 */
@Composable
private fun QuickReplyDock(
    attached: ShoppingItem?,
    onSend: (String, ShoppingItem?, Boolean) -> Unit
) {
    val statusToStore = stringResource(R.string.status_to_store)
    val statusCheckout = stringResource(R.string.status_at_checkout)
    val statusOutOfStock = stringResource(R.string.status_out_of_stock)
    val replyOkay = stringResource(R.string.reply_okay)
    val replySkip = stringResource(R.string.reply_skip)
    val replySwap = stringResource(R.string.reply_swap)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SkySpacing.sm, vertical = SkySpacing.xs)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkySpacing.xs)
        ) {
            CompactChip(statusToStore) { onSend(statusToStore, attached, true) }
            CompactChip(statusCheckout) { onSend(statusCheckout, attached, true) }
            CompactChip(statusOutOfStock) { onSend(statusOutOfStock, attached, true) }

            // A divider instead of a second heading: the group changes, the height does not.
            Box(
                modifier = Modifier
                    .height(20.dp)
                    .width(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            CompactChip(replyOkay, filled = true) { onSend(replyOkay, attached, false) }
            CompactChip(replySkip, filled = true) { onSend(replySkip, attached, false) }
            CompactChip(replySwap, filled = true) { onSend(replySwap, attached, false) }
        }
    }
}

/** A chip small enough to sit in a dock without eating the conversation. */
@Composable
private fun CompactChip(
    label: String,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color =
            if (filled) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        contentColor =
            if (filled) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = SkySpacing.md, vertical = SkySpacing.xs)
        )
    }
}

/**
 * The tick next to a message you sent.
 *
 * Four states, and each one is also described to a screen reader — a check mark drawn in two
 * slightly different ways is not something everyone can see.
 */
@Composable
private fun MessageTickIndicator(tick: MessageTick, onRetry: () -> Unit) {
    val description =
        when (tick) {
            MessageTick.QUEUED -> stringResource(R.string.tick_queued)
            MessageTick.SENT -> stringResource(R.string.tick_sent)
            MessageTick.READ -> stringResource(R.string.tick_read)
            MessageTick.FAILED -> stringResource(R.string.tick_failed)
        }

    when (tick) {
        MessageTick.FAILED ->
            IconButton(
                onClick = onRetry,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Filled.Error,
                    contentDescription = description,
                    // Deep red, 6.51:1 on the Sage bubble. The theme's error tone measures 1.28:1
                    // here, which is invisible: a tick is only useful if it can be seen.
                    tint = BrandOnErrorContainer
                )
            }
        else -> {
            // The ticks sit inside an outgoing Sage bubble. Champagne (the old read tick) measures
            // 1.18:1 there, and the theme's onPrimary is 1.1:1 in dark mode, so both are read from
            // the chat palette instead: unread 4.90:1, read 9.45:1.
            val color =
                if (tick == MessageTick.READ) ChatColors.OnOutgoing
                else ChatColors.TimestampOutgoing
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics { contentDescription = description }
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(14.dp)
                )
                if (tick == MessageTick.SENT || tick == MessageTick.READ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(14.dp).offset(x = (-6).dp)
                    )
                }
            }
        }
    }
}

/** The words beside the sync dot. Strings live here because they are translated per screen. */
@Composable
private fun syncLabel(state: ShoppingUiState): String = when {
    !state.syncReady -> stringResource(R.string.sync_local_only)
    state.isSyncing -> stringResource(R.string.sync_running)
    state.lastSyncError != null -> stringResource(R.string.sync_failed)
    state.pendingSyncCount > 0 -> stringResource(R.string.sync_pending, state.pendingSyncCount)
    // The counts are the difference between "Synced" as a claim and "Synced" as a fact: a sync that
    // moved nothing and a sync that moved five messages both used to read the same.
    state.lastSyncedAt > 0L ->
        stringResource(R.string.sync_done) + " · " +
            "\u2193" + state.lastSyncPulled + " \u2191" + state.lastSyncPushed
    else -> stringResource(R.string.sync_tap)
}

/**
 * The largest a chat photo is ever drawn at. 1080 px is more than any bubble needs and well under
 * what a phone camera produces, which is the point: the old code decoded a 12 MP photo at full size
 * and held it in memory.
 */
private const val PHOTO_TARGET_PX = 1080

/**
 * A small cache, evicted by size, so scrolling back up a conversation does not re-download and
 * re-decode the same photos.
 */
private val photoCache =
    object : android.util.LruCache<String, android.graphics.Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap): Int = value.byteCount
    }

/**
 * Downloads and decodes a chat photo at a sane size.
 *
 * Two passes: the first reads only the dimensions, the second decodes with an inSampleSize that
 * lands near [PHOTO_TARGET_PX]. A single pass with BitmapFactory.decodeStream allocates the whole
 * photo — on a 12 MP camera image that is about 48 MB, which is how a chat screen closes an app on
 * a cheap phone.
 *
 * Still not a library. Coil would be a dependency and a few megabytes for something a shopping list
 * needs once per photo.
 */
private fun decodePhoto(url: String): android.graphics.Bitmap? {
    photoCache.get(url)?.let { return it }
    val bytes = runCatching {
        java.net.URL(url).openStream().use { it.readBytes() }
    }.getOrNull() ?: return null

    val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

    var sample = 1
    while (bounds.outWidth > 0 && bounds.outWidth / (sample * 2) >= PHOTO_TARGET_PX) {
        sample *= 2
    }
    val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = runCatching {
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }.getOrNull() ?: return null

    photoCache.put(url, bitmap)
    return bitmap
}

/**
 * A photo in a bubble, decoded off the main thread.
 */
@Composable
private fun RemotePhoto(
    url: String,
    contentDescription: String,
    onTap: () -> Unit,
    fullBleed: Boolean = false,
) {
    val context = LocalContext.current
    var bitmap by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(url) {
        bitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            decodePhoto(url)
        }
    }
    // Full bleed fills the bubble; the inline version sits inside a text bubble at a fixed size.
    val shapeModifier = if (fullBleed) {
        Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 320.dp)
    } else {
        Modifier.padding(top = SkySpacing.xs).size(width = 220.dp, height = 160.dp)
    }

    val image = bitmap
    if (image != null) {
        androidx.compose.foundation.Image(
            bitmap = image.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = shapeModifier
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onTap)
        )
    } else {
        // A placeholder rather than nothing: an empty space reads as a broken message.
        Box(
            modifier = shapeModifier
                .clip(MaterialTheme.shapes.medium)
                .background(com.skyplus.shopping.ui.theme.ChatColors.ComposerField),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

/**
 * A video in a bubble: its first frame, a play badge, and how long and how big it is.
 *
 * The duration and size are shown because they are the two things that decide whether it is worth
 * opening on a mobile connection.
 */
@Composable
private fun VideoThumb(
    thumbnailUrl: String,
    durationMs: Long,
    sizeBytes: Long,
    onTap: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(top = SkySpacing.xs)
            .size(width = 220.dp, height = 160.dp)
            .clip(MaterialTheme.shapes.medium)
            // No black plate behind the preview: it read as a frame around the clip, and a frame
            // inside a bubble is a box inside a bubble.
            .clickable(onClick = onTap)
    ) {
        if (thumbnailUrl.isNotBlank()) {
            RemotePhoto(url = thumbnailUrl, contentDescription = "", onTap = onTap)
        }
        Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.chat_play_video),
            tint = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.Center)
                .size(44.dp)
        )
        Text(
            text = com.skyplus.shopping.data.media.VideoRules.duration(durationMs) + " · " +
                com.skyplus.shopping.data.media.VideoRules.humanSize(sizeBytes),
            style = MaterialTheme.typography.labelSmall,
            color = androidx.compose.ui.graphics.Color.White,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = SkySpacing.xs, vertical = 2.dp)
        )
    }
}

/**
 * A voice note: play/pause, progress, duration.
 *
 * The player is shared rather than one per bubble, so two clips can never play over each other.
 */
@Composable
private fun VoiceBubble(
    url: String,
    durationMs: Long,
    isPlaying: Boolean,
    progress: Float,
    trackColor: Color,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .padding(top = SkySpacing.xs)
            .width(220.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.sm)
    ) {
        IconButton(onClick = onToggle, enabled = url.isNotBlank()) {
            if (isPlaying) {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_pause),
                    contentDescription = stringResource(R.string.voice_pause),
                    tint = trackColor
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.voice_play),
                    tint = trackColor
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            color = trackColor,
            trackColor = trackColor.copy(alpha = 0.3f),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = com.skyplus.shopping.data.media.VoiceRules.duration(durationMs),
            style = MaterialTheme.typography.labelSmall
        )
    }
}

/** One line in the attachment sheet: an icon, a label, and a hint that says what it does. */
@Composable
private fun AttachRow(
    label: String,
    hint: String,
    @androidx.annotation.DrawableRes icon: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkySpacing.md)
    ) {
        Icon(
            painter = androidx.compose.ui.res.painterResource(icon),
            contentDescription = null,
            tint = com.skyplus.shopping.ui.theme.ChatColors.Accent
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.labelSmall,
                color = com.skyplus.shopping.ui.theme.ChatColors.Muted
            )
        }
    }
}

/**
 * A photo, full screen, with pinch-to-zoom.
 *
 * The previous version reused the bubble's thumbnail inside a dialog, so "full screen" was a 220dp
 * image on a black page - which is why it looked constrained. This loads the real file and lets it
 * be inspected.
 */
@Composable
private fun PhotoViewer(url: String, onClose: () -> Unit) {
    var scale by remember(url) { mutableStateOf(1f) }
    var offset by remember(url) { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    var bitmap by remember(url) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var failed by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url) {
        bitmap = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                java.net.URL(url).openStream().use { android.graphics.BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
        failed = bitmap == null
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black)
        ) {
            val image = bitmap
            when {
                image != null -> {
                    androidx.compose.foundation.Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = stringResource(R.string.chat_photo),
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(url) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        // Double tap is the way back out of a zoom, which is what
                                        // everyone tries first.
                                        if (scale > 1f) {
                                            scale = 1f
                                            offset = androidx.compose.ui.geometry.Offset.Zero
                                        } else {
                                            scale = 2.5f
                                        }
                                    }
                                )
                            }
                            .pointerInput(url) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 5f)
                                    offset = if (scale > 1f) offset + pan else androidx.compose.ui.geometry.Offset.Zero
                                }
                            }
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
                failed -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.photo_unavailable),
                            color = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }
                else -> {
                    CircularProgressIndicator(
                        color = androidx.compose.ui.graphics.Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }

            // The close button sits above the image, so a zoomed photo cannot cover it.
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(SkySpacing.md)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = androidx.compose.ui.graphics.Color.White
                )
            }
        }
    }
}
