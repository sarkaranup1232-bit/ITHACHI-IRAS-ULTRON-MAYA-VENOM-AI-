package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.ContactMatch
import com.example.core.ContactSafetyResolver
import com.example.core.HudSound
import com.example.core.PermissionInspector
import com.example.core.SoundFxEngine
import com.example.data.CallRecord
import com.example.data.MousomiDatabase
import com.example.service.LiveCallState
import com.example.service.MousomiInCallService
import com.example.ui.components.HudBackdrop
import com.example.ui.components.HudGlassCard
import com.example.ui.components.NeonBorderLightOverlay
import com.example.ui.components.StatusBadge
import com.example.ui.theme.CoreVisualMode
import com.example.ui.theme.CrimsonOrbitTheme
import com.example.ui.theme.HudMuted
import com.example.ui.theme.HudSilver
import com.example.ui.theme.HudWhite
import com.example.ui.theme.LocalHudAccents
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusError
import com.example.ui.theme.neonGlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Linked Companion Launcher App ("MAYA Dialer") shipped inside the same APK with its own
 * independent Home-Screen launcher icon & taskAffinity, directly linked to the MOUSOMI AI
 * Room database, Contact Safety Resolver, Telecom InCallService, and CallScreeningService.
 */
class MousomiDialerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialDial = intent?.data?.schemeSpecificPart.orEmpty()

        setContent {
            MousomiDialerScreen(
                initialNumber = initialDial,
                onOpenCoreApp = {
                    val i = Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                    startActivity(i)
                }
            )
        }
    }

    companion object {
        const val EXTRA_OPEN_ACTIVE_CALL = "extra_open_active_call"
    }
}

@Composable
private fun MousomiDialerScreen(
    initialNumber: String,
    onOpenCoreApp: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { MousomiDatabase.getInstance(context) }
    val soundEngine = remember { SoundFxEngine(context) }
    val permInspector = remember { PermissionInspector(context) }

    val callRecords by db.callRecordDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val liveCall by MousomiInCallService.liveCall.collectAsStateWithLifecycle()

    var dialedNumber by rememberSaveable { mutableStateOf(initialNumber) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var contacts by remember { mutableStateOf<List<ContactMatch>>(emptyList()) }
    var contactsGranted by remember { mutableStateOf(ContactSafetyResolver.hasContactsPermission(context)) }
    var dialerRoleHeld by remember { mutableStateOf(permInspector.isDefaultDialer()) }
    var screenerRoleHeld by remember { mutableStateOf(permInspector.isDefaultCallScreener()) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        contactsGranted = granted
        if (granted) contacts = ContactSafetyResolver.loadAllContacts(context)
    }

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && dialedNumber.isNotBlank()) {
            val uri = Uri.parse("tel:${dialedNumber.trim()}")
            runCatching { context.startActivity(Intent(Intent.ACTION_CALL, uri)) }
        }
    }

    val dialerRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        dialerRoleHeld = permInspector.isDefaultDialer()
        statusNotice = if (dialerRoleHeld) "MAYA Dialer set as Default Phone App." else "Default Phone role unchanged."
    }

    val screenerRoleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        screenerRoleHeld = permInspector.isDefaultCallScreener()
        statusNotice = if (screenerRoleHeld) "MAYA Call Shield active for screening incoming calls." else "Call Shield role unchanged."
    }

    LaunchedEffect(contactsGranted) {
        if (contactsGranted) contacts = ContactSafetyResolver.loadAllContacts(context)
    }

    val placeCall: (String) -> Unit = { target ->
        val clean = target.trim()
        if (clean.isNotBlank()) {
            soundEngine.play(HudSound.UI_TICK, haptic = true)
            val match = ContactSafetyResolver.lookupByNumber(context, clean)
            scope.launch {
                db.callRecordDao().insert(
                    CallRecord(
                        callerName = match.displayName,
                        phoneNumber = clean,
                        isSavedContact = match.isSaved,
                        direction = "OUTGOING",
                        handledBy = "USER",
                        transcriptSummary = if (match.isSaved) "Dialed saved contact." else "Dialed unsaved number."
                    )
                )
            }
            val uri = Uri.parse("tel:$clean")
            val hasCallPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
            val intent = if (hasCallPerm) Intent(Intent.ACTION_CALL, uri) else Intent(Intent.ACTION_DIAL, uri)
            runCatching { context.startActivity(intent) }.onFailure {
                if (!hasCallPerm) callPermLauncher.launch(Manifest.permission.CALL_PHONE)
            }
        }
    }

    CrimsonOrbitTheme(mode = CoreVisualMode.MAYA) {
        val accents = LocalHudAccents.current
        HudBackdrop(isBoosted = liveCall != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Header showing link to MOUSOMI AI Core
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianCard)
                            ) {
                                AsyncImage(
                                    model = CoreVisualMode.MAYA.orbDrawable,
                                    contentDescription = "MAYA Dialer icon",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column {
                                Text(
                                    text = "MAYA DIALER",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ).neonGlow(accents.primaryGlow, blur = 14f, alpha = 0.78f),
                                    color = HudWhite
                                )
                                Text(
                                    text = "LINKED TO MOUSOMI AI CORE • ${if (dialerRoleHeld) "DEFAULT PHONE" else "COMPANION MODE"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    color = if (dialerRoleHeld) StatusEmerald else accents.secondaryGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = onOpenCoreApp,
                            shape = CircleShape,
                            color = accents.primaryGlow.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, accents.primaryGlow),
                            modifier = Modifier.height(48.dp).testTag("dialer_open_core_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Filled.Hub, contentDescription = "Open MOUSOMI AI Core", tint = accents.primaryGlow, modifier = Modifier.size(16.dp))
                                Text("CORE AI", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            }
                        }
                    }

                    // Role Binding Banner (Set Default Phone & Call Screening Shield)
                    if (!dialerRoleHeld || !screenerRoleHeld) {
                        HudGlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Replace default dialer UI & activate MAYA Call Shield",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = HudWhite
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val roleIntent = permInspector.createDialerRoleIntent()
                                            if (roleIntent != null) dialerRoleLauncher.launch(roleIntent)
                                            else statusNotice = "Already Default Dialer or unsupported on this OS."
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (dialerRoleHeld) StatusEmerald else accents.primaryGlow),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(
                                            if (dialerRoleHeld) Icons.Filled.CheckCircle else Icons.Filled.PhoneInTalk,
                                            contentDescription = null,
                                            tint = if (dialerRoleHeld) StatusEmerald else accents.primaryGlow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(if (dialerRoleHeld) "DIALER SET" else "SET DEFAULT", maxLines = 1, color = HudWhite)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val sIntent = permInspector.createCallScreeningRoleIntent()
                                            if (sIntent != null) screenerRoleLauncher.launch(sIntent)
                                            else statusNotice = "Call Screening active or managed in Default Apps."
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (screenerRoleHeld) StatusEmerald else accents.secondaryGlow),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = if (screenerRoleHeld) StatusEmerald else accents.secondaryGlow,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text(if (screenerRoleHeld) "SHIELD ON" else "CALL SHIELD", maxLines = 1, color = HudWhite)
                                    }
                                }
                            }
                        }
                    }

                    // Active Incoming / Ongoing Neon MAYA Call Card
                    AnimatedVisibility(visible = liveCall != null) {
                        liveCall?.let { call ->
                            ActiveMayaCallCard(
                                call = call,
                                onAnswer = { MousomiInCallService.answerCall() },
                                onRejectOrEnd = { MousomiInCallService.rejectOrEndCall() },
                                onToggleMute = { MousomiInCallService.toggleMute() },
                                onToggleSpeaker = { MousomiInCallService.toggleSpeaker() },
                                onToggleHold = { MousomiInCallService.toggleHold() },
                                onLogMayaScreen = {
                                    MousomiInCallService.toggleSpeaker()
                                    val summary = if (call.isSavedContact) {
                                        "MAYA greeted saved caller ${call.callerName} on speakerphone & saved note."
                                    } else {
                                        "MAYA flagged unknown caller ${call.phoneNumber} for user consent before reply."
                                    }
                                    MousomiInCallService.updateScreeningNote(summary)
                                    statusNotice = summary
                                }
                            )
                        }
                    }

                    // 3-Tab Switcher: Keypad / Contacts / Transcripts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DialerTabChip("KEYPAD", Icons.Filled.Dialpad, selectedTab == 0, Modifier.weight(1f)) { selectedTab = 0 }
                        DialerTabChip("CONTACTS", Icons.Filled.People, selectedTab == 1, Modifier.weight(1f)) {
                            selectedTab = 1
                            if (!contactsGranted) contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
                        }
                        DialerTabChip("LOGS (${callRecords.size})", Icons.Filled.History, selectedTab == 2, Modifier.weight(1f)) { selectedTab = 2 }
                    }

                    // Tab Body
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            0 -> KeypadPane(
                                dialedNumber = dialedNumber,
                                onAppend = {
                                    soundEngine.play(HudSound.UI_TICK)
                                    if (dialedNumber.length < 20) dialedNumber += it
                                },
                                onBackspace = {
                                    if (dialedNumber.isNotEmpty()) dialedNumber = dialedNumber.dropLast(1)
                                },
                                onCall = { placeCall(dialedNumber) }
                            )

                            1 -> ContactsPane(
                                contacts = contacts,
                                granted = contactsGranted,
                                onRequestPermission = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) },
                                onCall = { placeCall(it.phoneNumber) }
                            )

                            2 -> CallLogsPane(
                                logs = callRecords,
                                onCallBack = { placeCall(it.phoneNumber) },
                                onClearLogs = { scope.launch { db.callRecordDao().clearAll() } }
                            )
                        }
                    }

                    statusNotice?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.secondaryGlow,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }

                NeonBorderLightOverlay(enabled = true, isActive = liveCall != null)
            }
        }
    }
}

@Composable
private fun ActiveMayaCallCard(
    call: LiveCallState,
    onAnswer: () -> Unit,
    onRejectOrEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleHold: () -> Unit,
    onLogMayaScreen: () -> Unit
) {
    val accents = LocalHudAccents.current
    val badgeColor = if (call.isSavedContact) StatusEmerald else StatusAmber
    HudGlassCard(highlightBorder = true, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusBadge(
                label = if (call.isSavedContact) "SAVED CONTACT VERIFIED" else "UNKNOWN NUMBER • ASK FIRST",
                activeColor = badgeColor,
                pulsing = true
            )
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(accents.primaryGlow.copy(alpha = 0.45f), ObsidianVoid)))
            ) {
                AsyncImage(
                    model = CoreVisualMode.MAYA.orbDrawable,
                    contentDescription = "MAYA caller shield avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Text(call.callerName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
            Text(call.phoneNumber, style = MaterialTheme.typography.bodySmall, color = HudSilver)
            if (call.mayaScreeningNote.isNotBlank()) {
                Text(call.mayaScreeningNote, style = MaterialTheme.typography.labelSmall, color = accents.secondaryGlow)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (call.isIncoming && !call.isActive) {
                    Button(
                        onClick = onAnswer,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = ObsidianVoid),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Answer", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ANSWER", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onLogMayaScreen,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accents.primaryGlow),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("MAYA NOTE", color = HudWhite, maxLines = 1)
                    }
                } else {
                    IconButton(onClick = onToggleMute) {
                        Icon(Icons.Filled.MicOff, contentDescription = "Mute", tint = if (call.isMuted) StatusAmber else HudWhite)
                    }
                    IconButton(onClick = onToggleSpeaker) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Speaker", tint = if (call.isSpeakerOn) accents.primaryGlow else HudWhite)
                    }
                    IconButton(onClick = onToggleHold) {
                        Icon(Icons.Filled.Pause, contentDescription = "Hold", tint = if (call.isOnHold) StatusAmber else HudWhite)
                    }
                }
                Button(
                    onClick = onRejectOrEnd,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = HudWhite),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = "Note: Android restricts silent third-party uplink injection & hidden call recording; MAYA uses speakerphone & visible transcript notes.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = HudMuted
            )
        }
    }
}

@Composable
private fun DialerTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accents = LocalHudAccents.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accents.primaryGlow.copy(alpha = 0.24f) else ObsidianCard.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (selected) accents.primaryGlow else accents.cardBorder),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) accents.primaryGlow else HudSilver, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite, maxLines = 1)
        }
    }
}

@Composable
private fun KeypadPane(
    dialedNumber: String,
    onAppend: (String) -> Unit,
    onBackspace: () -> Unit,
    onCall: () -> Unit
) {
    val accents = LocalHudAccents.current
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#")
    )
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        HudGlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dialedNumber.ifBlank { "Enter number…" },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp),
                    color = if (dialedNumber.isBlank()) HudMuted else HudWhite,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onBackspace) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = HudSilver)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            keys.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { digit ->
                        Surface(
                            onClick = { onAppend(digit) },
                            shape = RoundedCornerShape(18.dp),
                            color = ObsidianCard.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, accents.cardBorder),
                            modifier = Modifier.weight(1f).height(62.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(digit, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onCall,
            enabled = dialedNumber.isNotBlank(),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = StatusEmerald, contentColor = ObsidianVoid),
            modifier = Modifier.size(68.dp).testTag("dialer_call_button")
        ) {
            Icon(Icons.Filled.Call, contentDescription = "Place call", modifier = Modifier.size(28.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun ContactsPane(
    contacts: List<ContactMatch>,
    granted: Boolean,
    onRequestPermission: () -> Unit,
    onCall: (ContactMatch) -> Unit
) {
    if (!granted) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            HudGlassCard {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Contacts permission verifies saved callers vs unknown numbers.", color = HudWhite)
                    Button(onClick = onRequestPermission, modifier = Modifier.height(48.dp)) {
                        Text("ALLOW CONTACTS")
                    }
                }
            }
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(contacts) { c ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().clickable { onCall(c) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(18.dp))
                        Column {
                            Text(c.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            Text(c.phoneNumber, style = MaterialTheme.typography.labelSmall, color = HudSilver)
                        }
                    }
                    IconButton(onClick = { onCall(c) }) {
                        Icon(Icons.Filled.Call, contentDescription = "Call ${c.displayName}", tint = StatusEmerald)
                    }
                }
            }
        }
    }
}

@Composable
private fun CallLogsPane(
    logs: List<CallRecord>,
    onCallBack: (CallRecord) -> Unit,
    onClearLogs: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }
    Column(modifier = Modifier.fillMaxSize()) {
        if (logs.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = onClearLogs, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = StatusError, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("CLEAR LOGS", color = StatusError)
                }
            }
        }
        LazyColumn(
            contentPadding = PaddingValues(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(logs, key = { it.id }) { item ->
                val safeColor = if (item.isSavedContact) StatusEmerald else StatusAmber
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, safeColor.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    if (item.isSavedContact) Icons.Filled.Verified else Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = safeColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(item.callerName, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = HudWhite)
                            }
                            Text("${item.direction} • ${item.handledBy}", style = MaterialTheme.typography.labelSmall, color = safeColor)
                        }
                        Text("${item.phoneNumber} • ${fmt.format(Date(item.timestamp))}", style = MaterialTheme.typography.labelSmall, color = HudSilver)
                        if (item.transcriptSummary.isNotBlank()) {
                            Text(item.transcriptSummary, style = MaterialTheme.typography.bodySmall, color = HudWhite)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            OutlinedButton(onClick = { onCallBack(item) }, modifier = Modifier.height(48.dp)) {
                                Icon(Icons.Filled.Call, contentDescription = null, tint = StatusEmerald, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("CALL BACK", color = HudWhite)
                            }
                        }
                    }
                }
            }
        }
    }
}
