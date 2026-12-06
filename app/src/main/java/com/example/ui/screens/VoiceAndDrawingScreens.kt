package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.components.MonochromeWaveform
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.util.DateTimeUtils
import com.example.util.FileAttachmentHelper
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun VoiceRecorderDialog(
    onDismiss: () -> Unit,
    onRecordingSaved: (file: File, durationMs: Long, waveformCsv: String, transcript: String) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalNoteNodeColors.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    var isRecording by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var transcript by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val amplitudes = remember { mutableStateListOf<Float>() }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun releaseRecorder() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    fun startRecording() {
        try {
            val file = File(FileAttachmentHelper.getAttachmentsDir(context), "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioEncodingBitRate(128_000)
            mr.setAudioSamplingRate(44_100)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            outputFile = file
            recorder = mr
            isRecording = true
            isPaused = false
            elapsedMs = 0L
            amplitudes.clear()
            errorText = null

            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                runCatching {
                    val sr = SpeechRecognizer.createSpeechRecognizer(context)
                    sr.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {}
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {}
                        override fun onError(error: Int) {}
                        override fun onPartialResults(partialResults: Bundle?) {
                            val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = list?.firstOrNull().orEmpty()
                            if (text.isNotBlank()) transcript = text
                        }
                        override fun onResults(results: Bundle?) {
                            val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val text = list?.firstOrNull().orEmpty()
                            if (text.isNotBlank()) transcript = text
                        }
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    }
                    sr.startListening(intent)
                    speechRecognizer = sr
                }
            }
        } catch (e: Exception) {
            errorText = "Unable to start microphone: ${e.message ?: "hardware unavailable"}"
            releaseRecorder()
        }
    }

    LaunchedEffect(isRecording, isPaused) {
        while (isRecording && !isPaused) {
            delay(150L)
            elapsedMs += 150L
            val maxAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
            val norm = (maxAmp / 32767f).coerceIn(0.15f, 1f)
            amplitudes.add(norm)
            if (amplitudes.size > 48) amplitudes.removeAt(0)
        }
    }

    DisposableEffect(Unit) {
        onDispose { releaseRecorder() }
    }

    AlertDialog(
        onDismissRequest = {
            releaseRecorder()
            onDismiss()
        },
        title = { Text("VOICE NOTE", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp, letterSpacing = 1.4.sp) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!hasPermission) {
                    Text(
                        "Microphone permission is required to record voice memos locally on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                    ) {
                        Text("GRANT MICROPHONE")
                    }
                } else {
                    Text(
                        text = DateTimeUtils.formatDurationMs(elapsedMs),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 28.sp,
                        color = if (isRecording && !isPaused) colors.accent else colors.textPrimary
                    )
                    MonochromeWaveform(
                        amplitudes = amplitudes.toList(),
                        progress = if (isRecording) 1f else 0f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (transcript.isNotBlank()) {
                        Text(
                            text = transcript,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 3
                        )
                    }
                    if (errorText != null) {
                        Text(errorText!!, style = MaterialTheme.typography.bodySmall, color = colors.accent)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isRecording) {
                            Button(
                                onClick = { startRecording() },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                modifier = Modifier.size(64.dp).testTag("voice_record_start")
                            ) {
                                Icon(Icons.Outlined.Mic, contentDescription = "Start recording")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                        if (isPaused) {
                                            runCatching { recorder?.resume() }
                                            isPaused = false
                                        } else {
                                            runCatching { recorder?.pause() }
                                            isPaused = true
                                        }
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Icon(
                                    if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                    contentDescription = if (isPaused) "Resume" else "Pause"
                                )
                            }
                            Button(
                                onClick = {
                                    val file = outputFile
                                    val dur = elapsedMs
                                    val wave = amplitudes.joinToString(",") { String.format(Locale.US, "%.2f", it) }
                                    releaseRecorder()
                                    isRecording = false
                                    if (file != null && file.exists()) {
                                        onRecordingSaved(file, dur, wave, transcript)
                                    } else {
                                        onDismiss()
                                    }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                                modifier = Modifier.size(64.dp).testTag("voice_record_stop")
                            ) {
                                Icon(Icons.Outlined.Stop, contentDescription = "Stop and save")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = {
                releaseRecorder()
                outputFile?.delete()
                onDismiss()
            }) {
                Text("CANCEL")
            }
        }
    )
}
