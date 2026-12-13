package com.ak.launcher.feature.contacts

import android.Manifest
import android.graphics.BlurMaskFilter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ak.launcher.core.designsystem.AkColors
import com.ak.launcher.core.designsystem.LocalAkTextStyles
import com.ak.launcher.core.designsystem.NotchedCornerShape
import com.ak.launcher.core.designsystem.akActiveGlow
import com.ak.launcher.core.designsystem.components.AkCommandRow
import com.ak.launcher.core.designsystem.components.AkFramedPanel
import com.ak.launcher.core.designsystem.components.AkSearchBox
import com.ak.launcher.core.designsystem.components.AkWindowTitleBar
import com.ak.launcher.core.permissions.OptionalAccessStatus
import kotlinx.coroutines.launch

private val ContactsAzLetters = listOf("#") + ('A'..'Z').map { it.toString() }

@Composable
fun ContactsScreen(
    onBack: () -> Unit,
    viewModel: ContactsViewModel = hiltViewModel(),
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val styles = LocalAkTextStyles.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var activeRailLetter by remember { mutableStateOf<String?>(null) }
    var directDialInput by remember { mutableStateOf("") }

    val readLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onReadPermissionResult(granted)
    }

    val writeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onWritePermissionResult(granted)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                ContactsEvent.RequestReadPermission -> readLauncher.launch(Manifest.permission.READ_CONTACTS)
                ContactsEvent.RequestWritePermission -> writeLauncher.launch(Manifest.permission.WRITE_CONTACTS)
            }
        }
    }

    fun jumpToLetter(letter: String) {
        activeRailLetter = letter
        val idx = viewModel.indexForLetter(letter, uiState.contacts)
        if (idx >= 0) {
            scope.launch { listState.scrollToItem(idx) }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "AK // DIRECTORY",
                statusTag = if (uiState.accessStatus == OptionalAccessStatus.GRANTED) {
                    "${uiState.contacts.size} CONTACTS"
                } else {
                    "FALLBACK"
                },
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onBack,
            )

            if (uiState.accessStatus != OptionalAccessStatus.GRANTED) {
                // Just-in-time permission prompt + functional direct-number fallback
                AkFramedPanel(
                    modifier = Modifier.fillMaxWidth(),
                    active = true,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (uiState.accessStatus == OptionalAccessStatus.DENIED_FALLBACK) {
                                "Contacts permission was declined. You can still dial or message any number directly below, or grant access anytime."
                            } else {
                                "Grant Contacts access only if you want ak luncher to display your phone directory."
                            },
                            style = styles.consoleLine,
                            color = AkColors.Text,
                        )
                        AkCommandRow(
                            command = "Grant Contacts Access",
                            metaTag = "OPTIONAL",
                            leadingIcon = Icons.Outlined.Contacts,
                            active = true,
                            onClick = viewModel::requestReadAccess,
                        )

                        HorizontalDivider(thickness = 0.75.dp, color = AkColors.LineSubtle)

                        Text(
                            text = "DIRECT DIAL / SMS FALLBACK",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AkSearchBox(
                                query = directDialInput,
                                onQueryChange = { directDialInput = it },
                                placeholder = "ENTER PHONE NUMBER",
                                modifier = Modifier.weight(1f),
                            )
                            RoundOutlinedActionButton(
                                icon = Icons.Outlined.Call,
                                contentDescription = "Open dialer",
                                enabled = directDialInput.isNotBlank(),
                                onClick = { viewModel.dial(directDialInput) },
                            )
                            RoundOutlinedActionButton(
                                icon = Icons.AutoMirrored.Outlined.Message,
                                contentDescription = "Open SMS app",
                                enabled = directDialInput.isNotBlank(),
                                onClick = { viewModel.message(directDialInput) },
                            )
                        }
                    }
                }
            } else {
                // Search + Add Contact button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AkSearchBox(
                        query = uiState.searchQuery,
                        onQueryChange = viewModel::onSearchQueryChange,
                        placeholder = "SEARCH // NAME, PHONE OR EMAIL",
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .border(1.dp, AkColors.Cyan, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                            .background(AkColors.NavyTranslucent, NotchedCornerShape(6.dp, 0.dp, 6.dp, 0.dp))
                            .clickable(onClick = viewModel::beginAddContact),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Add contact",
                            tint = AkColors.Cyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // Filter chips: ALL | FAVORITES
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DirectoryFilterChip(
                        label = "ALL (${uiState.contacts.size})",
                        selected = !uiState.favoritesOnly,
                        onClick = { viewModel.setFavoritesOnly(false) },
                    )
                    DirectoryFilterChip(
                        label = "FAVORITES (${uiState.favoriteContacts.size})",
                        selected = uiState.favoritesOnly,
                        onClick = { viewModel.setFavoritesOnly(true) },
                    )
                }

                uiState.statusNotice?.let { notice ->
                    Text(
                        text = notice,
                        style = styles.consoleCaption,
                        color = AkColors.Red,
                    )
                }

                // Favorites horizontal ring strip
                if (!uiState.favoritesOnly &&
                    uiState.searchQuery.isEmpty() &&
                    uiState.favoriteContacts.isNotEmpty()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "FAVORITES",
                            style = styles.consoleCaption,
                            color = AkColors.SoftCyan,
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 8.dp),
                        ) {
                            items(uiState.favoriteContacts, key = { "fav_${it.id}" }) { contact ->
                                Column(
                                    modifier = Modifier
                                        .width(64.dp)
                                        .clickable { viewModel.openDetails(contact) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    ContactRingAvatar(
                                        contact = contact,
                                        size = 48.dp,
                                        active = true,
                                    )
                                    Text(
                                        text = contact.displayName,
                                        style = styles.consoleCaption.copy(fontSize = 10.sp),
                                        color = AkColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }

                // Directory list + A-Z Rail
                val presentLetters = remember(uiState.contacts) {
                    viewModel.availableLetters(uiState.contacts)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    ) {
                        if (uiState.contacts.isEmpty()) {
                            AkFramedPanel(modifier = Modifier.fillMaxSize()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "NO CONTACTS FOUND",
                                        style = styles.consoleLine,
                                        color = AkColors.TextMuted,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                items(uiState.contacts, key = { it.id }) { contact ->
                                    ContactDirectoryRow(
                                        contact = contact,
                                        onClick = { viewModel.openDetails(contact) },
                                        onCall = { number -> viewModel.dial(number) },
                                        onMessage = { number -> viewModel.message(number) },
                                    )
                                }
                            }
                        }

                        activeRailLetter?.let { letter ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 12.dp)
                                    .size(48.dp)
                                    .akActiveGlow(active = true, color = AkColors.Cyan, cornerCut = 8.dp)
                                    .background(
                                        AkColors.NavyTranslucent,
                                        NotchedCornerShape(8.dp, 0.dp, 8.dp, 0.dp),
                                    )
                                    .border(
                                        1.2.dp,
                                        AkColors.Cyan,
                                        NotchedCornerShape(8.dp, 0.dp, 8.dp, 0.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = letter,
                                    style = styles.hudNumberMedium,
                                    color = AkColors.Cyan,
                                )
                            }
                        }
                    }

                    ContactsAzRail(
                        availableLetters = presentLetters,
                        activeLetter = activeRailLetter,
                        onLetterSelected = ::jumpToLetter,
                        onRelease = { activeRailLetter = null },
                    )
                }
            }
        }

        // Contact Details Modal
        uiState.selectedContact?.let { contact ->
            ContactDetailsModal(
                contact = contact,
                onDismiss = viewModel::closeDetails,
                onToggleFavorite = { viewModel.requestToggleFavorite(contact) },
                onCall = { num -> viewModel.dial(num) },
                onMessage = { num -> viewModel.message(num) },
                onEdit = { viewModel.beginEditContact(contact) },
                onDelete = { viewModel.requestDeleteWithConfirmation(contact) },
            )
        }

        // Add / Edit Contact Modal
        when (val editor = uiState.editorState) {
            ContactEditorState.Closed -> Unit
            ContactEditorState.Add -> ContactEditorModal(
                title = "NEW CONTACT",
                initialName = "",
                initialPhone = "",
                initialEmail = "",
                onDismiss = viewModel::closeEditor,
                onSave = viewModel::saveContact,
            )
            is ContactEditorState.Edit -> ContactEditorModal(
                title = "EDIT CONTACT",
                initialName = editor.contact.displayName,
                initialPhone = editor.contact.primaryNumber.orEmpty(),
                initialEmail = editor.contact.emails.firstOrNull().orEmpty(),
                onDismiss = viewModel::closeEditor,
                onSave = viewModel::saveContact,
            )
        }

        // Delete Confirmation Modal
        uiState.pendingDeleteContact?.let { target ->
            DeleteContactConfirmModal(
                contact = target,
                onDismiss = viewModel::cancelDelete,
                onConfirm = viewModel::confirmDelete,
            )
        }
    }
}

@Composable
private fun ContactDirectoryRow(
    contact: ContactEntry,
    onClick: () -> Unit,
    onCall: (String) -> Unit,
    onMessage: (String) -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(topStartCut = 8.dp, bottomEndCut = 8.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AkColors.PanelTranslucent, shape)
            .border(0.9.dp, if (contact.isFavorite) AkColors.Cyan.copy(alpha = 0.7f) else AkColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ContactRingAvatar(
            contact = contact,
            size = 42.dp,
            active = contact.isFavorite,
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = contact.displayName,
                    style = styles.menuItem,
                    color = AkColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (contact.isFavorite) {
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = "Favorite",
                        tint = AkColors.Cyan,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = contact.primaryNumber ?: contact.emails.firstOrNull() ?: "NO NUMBER",
                style = styles.consoleCaption,
                color = AkColors.SoftCyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        contact.primaryNumber?.let { number ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RoundOutlinedActionButton(
                    icon = Icons.Outlined.Call,
                    contentDescription = "Call ${contact.displayName}",
                    onClick = { onCall(number) },
                )
                RoundOutlinedActionButton(
                    icon = Icons.AutoMirrored.Outlined.Message,
                    contentDescription = "Message ${contact.displayName}",
                    onClick = { onMessage(number) },
                )
            }
        }
    }
}

@Composable
private fun ContactRingAvatar(
    contact: ContactEntry,
    size: Dp,
    active: Boolean,
) {
    val styles = LocalAkTextStyles.current
    val glowModifier = if (active) {
        Modifier.drawBehind {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2.dp.toPx()
                    color = AkColors.Cyan.copy(alpha = 0.42f).toArgb()
                    maskFilter = BlurMaskFilter(6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                }
                canvas.nativeCanvas.drawCircle(
                    this.size.width / 2f,
                    this.size.height / 2f,
                    this.size.minDimension / 2f,
                    paint,
                )
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .size(size)
            .then(glowModifier)
            .border(1.4.dp, if (active) AkColors.Cyan else AkColors.Line, CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
            .background(AkColors.NavyTranslucent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (contact.avatar != null) {
            Image(
                bitmap = contact.avatar,
                contentDescription = contact.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Text(
                text = contact.initials,
                style = styles.menuItem.copy(fontSize = (size.value * 0.34f).sp),
                color = if (active) AkColors.Cyan else AkColors.Text,
            )
        }
    }
}

@Composable
private fun RoundOutlinedActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(AkColors.NavyTranslucent, CircleShape)
            .border(1.dp, if (enabled) AkColors.Cyan else AkColors.Line, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) AkColors.Cyan else AkColors.Line,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DirectoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    val shape = NotchedCornerShape(5.dp, 0.dp, 5.dp, 0.dp)
    Text(
        text = label,
        style = styles.consoleCaption,
        color = if (selected) AkColors.Cyan else AkColors.SoftCyan,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) AkColors.NavyTranslucent else AkColors.PanelTranslucent, shape)
            .border(0.9.dp, if (selected) AkColors.Cyan else AkColors.Line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun ContactsAzRail(
    availableLetters: Set<String>,
    activeLetter: String?,
    onLetterSelected: (String) -> Unit,
    onRelease: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    var railHeightPx by remember { mutableIntStateOf(1) }

    fun letterAtY(y: Float): String {
        val fraction = (y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
        val idx = (fraction * ContactsAzLetters.size).toInt().coerceIn(0, ContactsAzLetters.lastIndex)
        return ContactsAzLetters[idx]
    }

    Column(
        modifier = Modifier
            .width(26.dp)
            .fillMaxHeight()
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(availableLetters) {
                detectVerticalDragGestures(
                    onDragStart = { offset -> onLetterSelected(letterAtY(offset.y)) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        onLetterSelected(letterAtY(change.position.y))
                    },
                    onDragEnd = onRelease,
                    onDragCancel = onRelease,
                )
            }
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        ContactsAzLetters.forEach { letter ->
            val hasContacts = letter in availableLetters
            val isActive = letter == activeLetter
            Text(
                text = letter,
                style = styles.consoleCaption.copy(fontSize = 9.sp, lineHeight = 10.sp),
                color = when {
                    isActive -> AkColors.Cyan
                    hasContacts -> AkColors.SoftCyan
                    else -> AkColors.LineSubtle
                },
                modifier = Modifier.clickable(enabled = hasContacts) {
                    onLetterSelected(letter)
                    onRelease()
                },
            )
        }
    }
}

@Composable
private fun ContactDetailsModal(
    contact: ContactEntry,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCall: (String) -> Unit,
    onMessage: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val styles = LocalAkTextStyles.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.76f))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "CONTACT DOSSIER",
                statusTag = if (contact.isFavorite) "FAVORITE" else "ENTRY",
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )

            AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ContactRingAvatar(
                            contact = contact,
                            size = 64.dp,
                            active = contact.isFavorite,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = contact.displayName,
                                style = styles.windowTitle,
                                color = AkColors.Text,
                            )
                            Text(
                                text = "ID // ${contact.id}",
                                style = styles.consoleCaption,
                                color = AkColors.SoftCyan,
                            )
                        }
                        RoundOutlinedActionButton(
                            icon = if (contact.isFavorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Toggle favorite",
                            onClick = onToggleFavorite,
                        )
                    }

                    HorizontalDivider(thickness = 0.75.dp, color = AkColors.LineSubtle)

                    if (contact.phoneNumbers.isEmpty()) {
                        Text("NO PHONE NUMBERS", style = styles.consoleCaption, color = AkColors.TextMuted)
                    } else {
                        contact.phoneNumbers.forEach { number ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = number,
                                    style = styles.consoleLine,
                                    color = AkColors.Text,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    RoundOutlinedActionButton(
                                        icon = Icons.Outlined.Call,
                                        contentDescription = "Dial $number",
                                        onClick = { onCall(number) },
                                    )
                                    RoundOutlinedActionButton(
                                        icon = Icons.AutoMirrored.Outlined.Message,
                                        contentDescription = "SMS $number",
                                        onClick = { onMessage(number) },
                                    )
                                }
                            }
                        }
                    }

                    if (contact.emails.isNotEmpty()) {
                        HorizontalDivider(thickness = 0.75.dp, color = AkColors.LineSubtle)
                        contact.emails.forEach { email ->
                            Text(
                                text = email,
                                style = styles.consoleLine,
                                color = AkColors.SoftCyan,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AkCommandRow(
                            command = "Edit",
                            leadingIcon = Icons.Outlined.Edit,
                            active = true,
                            modifier = Modifier.weight(1f),
                            onClick = onEdit,
                        )
                        AkCommandRow(
                            command = "Delete",
                            leadingIcon = Icons.Outlined.DeleteOutline,
                            isLockedOrRisky = true,
                            modifier = Modifier.weight(1f),
                            onClick = onDelete,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactEditorModal(
    title: String,
    initialName: String,
    initialPhone: String,
    initialEmail: String,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, email: String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.78f))
            .imePadding()
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = title,
                active = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(modifier = Modifier.fillMaxWidth(), active = true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AkSearchBox(
                        query = name,
                        onQueryChange = { name = it },
                        placeholder = "NAME (REQUIRED)",
                    )
                    AkSearchBox(
                        query = phone,
                        onQueryChange = { phone = it },
                        placeholder = "PHONE NUMBER",
                    )
                    AkSearchBox(
                        query = email,
                        onQueryChange = { email = it },
                        placeholder = "EMAIL ADDRESS",
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    AkCommandRow(
                        command = "Save Contact",
                        active = name.isNotBlank(),
                        onClick = { onSave(name, phone, email) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteContactConfirmModal(
    contact: ContactEntry,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val styles = LocalAkTextStyles.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AkColors.Background.copy(alpha = 0.82f))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) { },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AkWindowTitleBar(
                title = "CONFIRM DELETE",
                statusTag = "RISKY",
                isLockedOrRisky = true,
                trailingActionIcon = Icons.Outlined.Close,
                onTrailingAction = onDismiss,
            )
            AkFramedPanel(
                modifier = Modifier.fillMaxWidth(),
                isLockedOrRisky = true,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Permanently delete '${contact.displayName}' from your phone contacts?",
                        style = styles.consoleLine,
                        color = AkColors.Text,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AkCommandRow(
                            command = "Cancel",
                            modifier = Modifier.weight(1f),
                            onClick = onDismiss,
                        )
                        AkCommandRow(
                            command = "Delete",
                            leadingIcon = Icons.Outlined.DeleteOutline,
                            isLockedOrRisky = true,
                            modifier = Modifier.weight(1f),
                            onClick = onConfirm,
                        )
                    }
                }
            }
        }
    }
}
