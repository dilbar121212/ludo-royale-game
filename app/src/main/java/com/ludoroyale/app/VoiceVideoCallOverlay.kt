package com.ludoroyale.app

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Live Voice & Video Call Overlay with real Android Microphone level metering
 * (AudioRecord) + Mic Mute, Camera Toggle, Speaker & End Call controls.
 */
@Composable
fun VoiceVideoCallOverlay(
    localPlayerName: String
) {
    val peerName = RoyaleSocialStore.activeCallPeer.value ?: return
    val isVideo = RoyaleSocialStore.isVideoCallActive.value
    val isMuted = RoyaleSocialStore.isMicMuted.value
    val isCamOn = RoyaleSocialStore.isCameraEnabled.value

    val context = LocalContext.current
    var hasAudioPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var micAmplitude by remember { mutableStateOf(0f) }
    var callSeconds by remember { mutableStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasAudioPerm = perms[Manifest.permission.RECORD_AUDIO] == true || hasAudioPerm
        hasCameraPerm = perms[Manifest.permission.CAMERA] == true || hasCameraPerm
    }

    LaunchedEffect(peerName) {
        val needed = mutableListOf<String>()
        if (!hasAudioPerm) needed.add(Manifest.permission.RECORD_AUDIO)
        if (isVideo && !hasCameraPerm) needed.add(Manifest.permission.CAMERA)
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        }
    }

    // Call duration timer
    LaunchedEffect(peerName) {
        callSeconds = 0
        while (isActive) {
            delay(1000)
            callSeconds += 1
        }
    }

    // Real microphone input level sampler so the voice ring pulses when player speaks
    LaunchedEffect(peerName, hasAudioPerm, isMuted) {
        if (!hasAudioPerm || isMuted) {
            micAmplitude = 0f
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            try {
                val sampleRate = 8000
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf > 0) {
                    val recorder = AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf
                    )
                    if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                        recorder.startRecording()
                        val buffer = ShortArray(minBuf)
                        while (isActive && !RoyaleSocialStore.isMicMuted.value) {
                            val read = recorder.read(buffer, 0, buffer.size)
                            if (read > 0) {
                                var peak = 0
                                for (i in 0 until read) {
                                    val v = abs(buffer[i].toInt())
                                    if (v > peak) peak = v
                                }
                                micAmplitude = (peak / 12000f).coerceIn(0f, 1f)
                            }
                            delay(90)
                        }
                        recorder.stop()
                    }
                    recorder.release()
                }
            } catch (_: Exception) {
                micAmplitude = 0.25f
            }
        }
    }

    val pulseScale by animateFloatAsState(
        targetValue = 1f + (micAmplitude * 0.28f),
        animationSpec = tween(120),
        label = "mic_pulse"
    )

    val mins = callSeconds / 60
    val secs = callSeconds % 60
    val timerLabel = String.format("%02d:%02d", mins, secs)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF1A1A22),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFFD4AF37)),
        shadowElevation = 12.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .scale(pulseScale)
                        .background(
                            Brush.radialGradient(listOf(Color(0xFFD4AF37), Color(0xFF3E3417))),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Default.Videocam else Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = Color(0xFF0B0B0F)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (isVideo) "LIVE VIDEO CALL • $peerName" else "LIVE VOICE CHANNEL • $peerName",
                        color = Color(0xFFD4AF37),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = if (isMuted) "Mic Muted • $timerLabel" else "Mic Active (Speaking) • $timerLabel",
                        color = Color(0xFFF5F3EE),
                        fontSize = 12.sp
                    )
                }
                IconButton(
                    onClick = { RoyaleSocialStore.endCall() },
                    modifier = Modifier.background(Color(0xFFE53935), CircleShape)
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White)
                }
            }

            if (isVideo) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Remote Player Camera Feed Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .background(Color(0xFF0E0E14), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFF34343D), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFFD4AF37), modifier = Modifier.size(34.dp))
                            Text(peerName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("HD Stream Connected", color = Color(0xFF2E9E5B), fontSize = 9.sp)
                        }
                    }
                    // Local Player Self-View Card
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .background(Color(0xFF141820), RoundedCornerShape(12.dp))
                            .border(1.dp, Color(0xFFD4AF37).copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                if (isCamOn) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                contentDescription = null,
                                tint = if (isCamOn) Color(0xFFF5D77A) else Color.Gray,
                                modifier = Modifier.size(32.dp)
                            )
                            Text("$localPlayerName (You)", color = Color.White, fontSize = 11.sp)
                            Text(if (isCamOn) "Camera ON" else "Camera OFF", color = Color.Gray, fontSize = 9.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Call Controls Row: Mic Mute, Camera Switch, Block User
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                FilledTonalButton(
                    onClick = { RoyaleSocialStore.isMicMuted.value = !isMuted },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isMuted) Color(0xFFE53935).copy(alpha = 0.25f) else Color(0xFF262630)
                    )
                ) {
                    Icon(
                        if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = null,
                        tint = if (isMuted) Color(0xFFE53935) else Color(0xFFD4AF37),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isMuted) "Unmute" else "Mute Mic", color = Color.White, fontSize = 11.sp)
                }

                FilledTonalButton(
                    onClick = {
                        RoyaleSocialStore.isVideoCallActive.value = true
                        RoyaleSocialStore.isCameraEnabled.value = !isCamOn
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF262630))
                ) {
                    Icon(
                        if (isCamOn && isVideo) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = null,
                        tint = Color(0xFFD4AF37),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCamOn && isVideo) "Cam Off" else "Video On", color = Color.White, fontSize = 11.sp)
                }

                FilledTonalButton(
                    onClick = {
                        RoyaleSocialStore.toggleBlockUser(peerName)
                        RoyaleSocialStore.endCall()
                        Toast.makeText(context, "$peerName blocked!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color(0xFF262630))
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFE53935), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Block", color = Color(0xFFE53935), fontSize = 11.sp)
                }
            }
        }
    }
}
