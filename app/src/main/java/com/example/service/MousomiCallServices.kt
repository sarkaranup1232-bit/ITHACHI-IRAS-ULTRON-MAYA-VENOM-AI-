package com.example.service

import android.content.Intent
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallScreeningService
import android.telecom.InCallService
import com.example.MousomiDialerActivity
import com.example.core.ContactSafetyResolver
import com.example.data.CallRecord
import com.example.data.MousomiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LiveCallState(
    val callerName: String,
    val phoneNumber: String,
    val isSavedContact: Boolean,
    val isIncoming: Boolean,
    val isActive: Boolean,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val isOnHold: Boolean = false,
    val mayaScreeningNote: String = ""
)

/**
 * Real Android Telecom [CallScreeningService] that inspects incoming callers against
 * saved contacts, saves call-screening logs to the shared MOUSOMI Room database, and
 * flags unknown numbers for explicit user approval (never silently blocking saved contacts).
 */
class MousomiCallScreeningService : CallScreeningService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val number = callDetails.handle?.schemeSpecificPart.orEmpty()
        val match = ContactSafetyResolver.lookupByNumber(this, number)
        val note = if (match.isSaved) {
            "Saved contact verified (${match.displayName}). Allowed normal ring & MAYA caller card."
        } else {
            "Unknown number ($number). Flagged for user approval before answering."
        }

        scope.launch {
            runCatching {
                MousomiDatabase.getInstance(applicationContext).callRecordDao().insert(
                    CallRecord(
                        callerName = match.displayName,
                        phoneNumber = number.ifBlank { "Private" },
                        isSavedContact = match.isSaved,
                        direction = "SCREENED",
                        handledBy = "MAYA",
                        transcriptSummary = note
                    )
                )
            }
        }

        MousomiInCallService.publishScreeningNote(match.displayName, number, match.isSaved, note)

        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(callDetails, response)
    }
}

/**
 * Real Android [InCallService] powering the linked MAYA Dialer UI.
 * Displays active/incoming calls with caller verification (Saved vs Unknown),
 * audio route controls (Speaker / Mute / Hold), and saves call logs to Room DB.
 */
class MousomiInCallService : InCallService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var currentCall: Call? = null
    private var callStartTimeMs: Long = 0L

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            updateCallState(call, state)
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        currentCall?.unregisterCallback(callCallback)
        currentCall = call
        callStartTimeMs = System.currentTimeMillis()
        activeService = this
        call.registerCallback(callCallback)
        updateCallState(call, readCallState(call))

        // Launch linked neon MAYA Dialer caller UI cleanly
        val intent = Intent(this, MousomiDialerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MousomiDialerActivity.EXTRA_OPEN_ACTIVE_CALL, true)
        }
        runCatching { startActivity(intent) }
    }

    private fun readCallState(call: Call): Int {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            call.details?.state ?: Call.STATE_NEW
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        val durationSec = ((System.currentTimeMillis() - callStartTimeMs) / 1000L).toInt().coerceAtLeast(0)
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val match = ContactSafetyResolver.lookupByNumber(this, number)
        val note = _liveCall.value?.mayaScreeningNote.orEmpty()

        scope.launch {
            runCatching {
                MousomiDatabase.getInstance(applicationContext).callRecordDao().insert(
                    CallRecord(
                        callerName = match.displayName,
                        phoneNumber = number.ifBlank { "Unknown" },
                        isSavedContact = match.isSaved,
                        direction = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q &&
                            call.details?.callDirection == Call.Details.DIRECTION_OUTGOING
                        ) "OUTGOING" else "INCOMING",
                        handledBy = if (note.isNotBlank()) "MAYA" else "USER",
                        durationSec = durationSec,
                        transcriptSummary = note.ifBlank { "Call ended (${durationSec}s)." }
                    )
                )
            }
        }

        call.unregisterCallback(callCallback)
        if (currentCall === call) {
            currentCall = null
            _liveCall.value = null
        }
        if (activeService === this) {
            activeService = null
        }
    }

    @Suppress("DEPRECATION")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        super.onCallAudioStateChanged(audioState)
        audioState ?: return
        _liveCall.value = _liveCall.value?.copy(
            isMuted = audioState.isMuted,
            isSpeakerOn = audioState.route == CallAudioState.ROUTE_SPEAKER
        )
    }

    private fun updateCallState(call: Call, state: Int) {
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val match = ContactSafetyResolver.lookupByNumber(this, number)
        val existingNote = _liveCall.value?.mayaScreeningNote.orEmpty()
        val isIncoming = state == Call.STATE_RINGING
        val isActive = state == Call.STATE_ACTIVE || state == Call.STATE_DIALING || state == Call.STATE_CONNECTING
        val isHold = state == Call.STATE_HOLDING
        _liveCall.value = LiveCallState(
            callerName = match.displayName,
            phoneNumber = number.ifBlank { "Unknown" },
            isSavedContact = match.isSaved,
            isIncoming = isIncoming,
            isActive = isActive,
            isOnHold = isHold,
            isMuted = _liveCall.value?.isMuted ?: false,
            isSpeakerOn = _liveCall.value?.isSpeakerOn ?: false,
            mayaScreeningNote = existingNote
        )
    }

    companion object {
        @Volatile
        private var activeService: MousomiInCallService? = null

        private val _liveCall = MutableStateFlow<LiveCallState?>(null)
        val liveCall: StateFlow<LiveCallState?> = _liveCall.asStateFlow()

        fun publishScreeningNote(name: String, number: String, isSaved: Boolean, note: String) {
            val prev = _liveCall.value
            _liveCall.value = prev?.copy(mayaScreeningNote = note)
                ?: LiveCallState(
                    callerName = name,
                    phoneNumber = number,
                    isSavedContact = isSaved,
                    isIncoming = true,
                    isActive = false,
                    mayaScreeningNote = note
                )
        }

        fun answerCall() {
            activeService?.currentCall?.answer(0)
        }

        fun rejectOrEndCall() {
            val c = activeService?.currentCall ?: return
            val state = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                c.details?.state ?: Call.STATE_DISCONNECTED
            } else {
                @Suppress("DEPRECATION")
                c.state
            }
            if (state == Call.STATE_RINGING) {
                c.reject(false, null)
            } else {
                c.disconnect()
            }
        }

        fun toggleMute() {
            val svc = activeService ?: return
            val next = !(_liveCall.value?.isMuted ?: false)
            svc.setMuted(next)
            _liveCall.value = _liveCall.value?.copy(isMuted = next)
        }

        @Suppress("DEPRECATION")
        fun toggleSpeaker() {
            val svc = activeService ?: return
            val next = !(_liveCall.value?.isSpeakerOn ?: false)
            svc.setAudioRoute(
                if (next) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_EARPIECE
            )
            _liveCall.value = _liveCall.value?.copy(isSpeakerOn = next)
        }

        fun toggleHold() {
            val c = activeService?.currentCall ?: return
            if (_liveCall.value?.isOnHold == true) c.unhold() else c.hold()
        }

        fun updateScreeningNote(note: String) {
            _liveCall.value = _liveCall.value?.copy(mayaScreeningNote = note)
        }
    }
}
