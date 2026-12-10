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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import com.skyplus.shopping.ui.animationsEnabled
import com.skyplus.shopping.ui.components.SkyBubble
import com.skyplus.shopping.ui.components.SkyBubbleSide
import com.skyplus.shopping.ui.components.SkyField
import com.skyplus.shopping.ui.components.SkyRow
import com.skyplus.shopping.ui.components.SkySheet
import com.skyplus.shopping.ui.components.SyncStatusPill
import com.skyplus.shopping.ui.skyFadeSpec
import com.skyplus.shopping.ui.skyPlacementSpec
import com.skyplus.shopping.ui.formatQuantity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import com.skyplus.shopping.ui.unitLabelRes
import com.skyplus.shopping.ui.ShoppingUiState
import com.skyplus.shopping.ui.motionDuration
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

    // Captured here rather than inside the effect: `animationsEnabled` is a composable read.
    val scrollInstantly = !animationsEnabled()
    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            val newest = state.chatMessages.size - 1
            if (scrollInstantly) listState.scrollToItem(newest) else listState.animateScrollToItem(newest)
        }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding().testTag("screen_chat")) {
        Column(
            modifier = Modifier.padding(horizontal = SkySpacing.lg, vertical = SkySpacing.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.chat_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                // The same pill the list shows: a message waiting to send is exactly the moment
                // someone needs to know the cloud is not reachable.
                SyncStatusPill(state = state, onSyncNow = onSyncNow)
                TextButton(onClick = onOpenPlans) {
                    Text(stringResource(R.string.plans_open))
                }
            }
        }

        HorizontalDivider()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .background(com.skyplus.shopping.ui.theme.ChatColors.Canvas),
            contentPadding = PaddingValues(SkySpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SkySpacing.sm)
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
                    // Token-driven list motion. Material's default spring here ignored the system
                    // "remove animations" setting, so a reduced-motion user still got a bouncy list.
                    val itemFade = skyFadeSpec()
                    val itemPlacement = skyPlacementSpec()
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
                        modifier = Modifier.animateItem(
                            fadeInSpec = itemFade,
                            placementSpec = itemPlacement,
                            fadeOutSpec = itemFade,
                        ),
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

        HorizontalDivider()

        Column(
            modifier = Modifier
                .background(com.skyplus.shopping.ui.theme.ChatColors.Canvas)
                // The composer has to sit on top of the keyboard, not behind it. Without this the
                // input is hidden the moment the user starts typing - the "keyboard gap".
                .imePadding()
                .padding(SkySpacing.sm)
        ) {
            AnimatedVisibility(
                visible = convertedNotice != null,
                enter = fadeIn(tween(motion)),
                exit = fadeOut(tween(motion))
            ) {
                Text(
                    text = stringResource(R.string.chat_converted, convertedNotice.orEmpty()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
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
            // Quick replies sit here, next to the thumb, instead of at the top of the screen: the
            // top of a chat is the hardest place on a phone to reach one-handed, and every row up
            // there is a row of conversation the user cannot see.
            QuickReplyDock(
                attached = attached,
                onSend = onSend
            )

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
                        color = MaterialTheme.colorScheme.error,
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
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissPhotoError) { Text("OK") }
                    }
                }
                else -> Unit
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
                SkyField(
                    value = input,
                    onValueChange = { input = it.take(300) },
                    // No label: the hint sits inside the field, as it does today.
                    label = null,
                    placeholder = stringResource(R.string.chat_hint),
                    singleLine = false,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.extraLarge,
                    testTag = "chat_composer",
                    // No focus ring in the conversation: the composer's own colour is the affordance.
                    focusBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                        focusedContainerColor = com.skyplus.shopping.ui.theme.ChatColors.ComposerField,
                        unfocusedContainerColor = com.skyplus.shopping.ui.theme.ChatColors.ComposerField,
                        focusedTextColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
                        unfocusedTextColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
                        focusedPlaceholderColor = com.skyplus.shopping.ui.theme.ChatColors.Muted,
                        unfocusedPlaceholderColor = com.skyplus.shopping.ui.theme.ChatColors.Muted,
                        cursorColor = com.skyplus.shopping.ui.theme.ChatColors.Accent,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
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
                                Icons.Filled.Send,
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
        SkySheet(
            title = stringResource(R.string.chat_attach_title),
            onDismissRequest = { showAttachDialog = false },
            containerColor = com.skyplus.shopping.ui.theme.ChatColors.ComposerBar,
            contentColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
            titleColor = com.skyplus.shopping.ui.theme.ChatColors.Muted,
            titleStyle = MaterialTheme.typography.titleSmall,
            testTag = "chat_attach_sheet",
        ) {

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

    viewerUrl?.let { url ->
        PhotoViewer(url = url, onClose = { viewerUrl = null })
    }

    playerUrl?.let { ref ->
        // The clip is private, so the address and the token are both resolved before the player is
        // built. `VideoView.setVideoURI(uri, headers)` repeats them on every range request, which is
        // what a video needs to seek at all.
        var videoUri by remember(ref) { mutableStateOf<android.net.Uri?>(null) }
        var videoHeaders by remember(ref) { mutableStateOf<Map<String, String>>(emptyMap()) }
        LaunchedEffect(ref) {
            // authorizedRequest refuses any address that is not on the configured Worker origin, and
            // it asks for the token only after that check - so a chat row cannot name a host and
            // collect the viewer's credential.
            val request = runCatching {
                com.skyplus.shopping.data.media.MediaAccess.authorizedRequest(ref)
            }.getOrNull()
            if (request != null) {
                videoHeaders = request.headers
                videoUri = android.net.Uri.parse(request.url)
            }
        }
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
                val uri = videoUri
                val headers = videoHeaders
                if (uri != null) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            android.widget.VideoView(ctx).apply {
                                setMediaController(android.widget.MediaController(ctx).also { it.setAnchorView(this) })
                                setVideoURI(uri, headers)
                                setOnPreparedListener { it.isLooping = false; start() }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = androidx.compose.ui.graphics.Color.White,
                        strokeWidth = 2.dp
                    )
                }
            }
        }
    }

    actionTarget?.let { message ->
        SkySheet(
            title = message.text,
            onDismissRequest = { actionTarget = null },
            testTag = "chat_message_actions",
        ) {
            SkyRow(
                title = stringResource(R.string.chat_convert_item),
                onClick = {
                    onConvert(message)
                    convertedNotice = message.text
                    actionTarget = null
                },
                testTag = "chat_action_convert",
            )
            // Copy second: it is the harmless action, and the one people reach for when a message
            // contains an address or a price they need elsewhere.
            SkyRow(
                title = stringResource(R.string.chat_copy),
                onClick = {
                    val clipboard =
                        context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                            as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("message", message.text)
                    )
                    actionTarget = null
                },
                testTag = "chat_action_copy",
            )
            SkyRow(
                title = stringResource(R.string.chat_delete),
                onClick = {
                    onDelete(message)
                    actionTarget = null
                },
                testTag = "chat_action_delete",
            )
        }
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

        SkyBubble(
            side = if (isMine) SkyBubbleSide.Mine else SkyBubbleSide.Theirs,
            modifier = modifier.widthIn(max = 300.dp),
            // The chat has its own palette: a dark canvas makes photos look like photos, and every
            // pair here was checked for contrast rather than picked by eye.
            containerColor = when {
                isMedia -> com.skyplus.shopping.ui.theme.ChatColors.Incoming
                isMine -> com.skyplus.shopping.ui.theme.ChatColors.Outgoing
                else -> com.skyplus.shopping.ui.theme.ChatColors.Incoming
            },
            contentColor = if (isMine) com.skyplus.shopping.ui.theme.ChatColors.OnOutgoing
            else com.skyplus.shopping.ui.theme.ChatColors.OnIncoming,
            onLongClick = onLongPress,
            // The bubble pads its own content: a photo must stay edge to edge.
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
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
                        style = MaterialTheme.typography.labelSmall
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
                    tint = MaterialTheme.colorScheme.error
                )
            }
        else -> {
            val color =
                if (tick == MessageTick.READ) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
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

/** True when two timestamps fall on the same calendar day. */
private fun sameDay(a: Long, b: Long): Boolean {
    val first = java.util.Calendar.getInstance().apply { timeInMillis = a }
    val second = java.util.Calendar.getInstance().apply { timeInMillis = b }
    return first.get(java.util.Calendar.YEAR) == second.get(java.util.Calendar.YEAR) &&
        first.get(java.util.Calendar.DAY_OF_YEAR) == second.get(java.util.Calendar.DAY_OF_YEAR)
}

/** "Today", "Yesterday", or a date. A divider that says 09/12/2026 every time helps nobody. */
private fun dayLabel(millis: Long): String {
    val now = java.util.Calendar.getInstance()
    val then = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    val sameYear = now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR)
    return when {
        sameDay(millis, System.currentTimeMillis()) -> "Today"
        sameDay(millis, System.currentTimeMillis() - 86_400_000L) -> "Yesterday"
        sameYear -> java.text.SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))
        else -> java.text.SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}

/**
 * A photo in a bubble, decoded off the main thread.
 *
 * Deliberately not a library: one bitmap, one size, no cache. Coil would be a dependency and a few
 * megabytes for something a shopping list needs exactly once per photo.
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
            runCatching {
                // Private media: the read carries the viewer's ID token and fails closed when there
                // is none, instead of showing a spinner that never resolves.
                com.skyplus.shopping.data.media.MediaAccess.openStream(url).use {
                    android.graphics.BitmapFactory.decodeStream(it)
                }
            }.getOrNull()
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
            .background(androidx.compose.ui.graphics.Color.Black)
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
                    contentDescription = stringResource(R.string.voice_pause)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.voice_play)
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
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
    SkyRow(
        title = label,
        supporting = hint,
        leading = {
            Icon(
                painter = androidx.compose.ui.res.painterResource(icon),
                contentDescription = null,
                tint = com.skyplus.shopping.ui.theme.ChatColors.Accent
            )
        },
        onClick = onClick,
        titleColor = com.skyplus.shopping.ui.theme.ChatColors.OnCanvas,
        supportingColor = com.skyplus.shopping.ui.theme.ChatColors.Muted,
        supportingStyle = MaterialTheme.typography.labelSmall,
        testTag = "chat_attach_row",
    )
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
                // Same authenticated read as the thumbnail: the full-size photo is private too.
                com.skyplus.shopping.data.media.MediaAccess.openStream(url).use {
                    android.graphics.BitmapFactory.decodeStream(it)
                }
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
