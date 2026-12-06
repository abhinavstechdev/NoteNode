package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.NoteNodeApplication
import com.example.data.local.NoteWithDetails
import com.example.ui.components.DotMatrixHeading
import com.example.ui.components.NothingCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNoteNodeColors
import com.example.ui.theme.NoteNodeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SingleNoteWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setResult(Activity.RESULT_CANCELED)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as NoteNodeApplication

        setContent {
            NoteNodeTheme {
                val colors = LocalNoteNodeColors.current
                var notes by remember { mutableStateOf<List<NoteWithDetails>>(emptyList()) }
                var selectedId by remember { mutableStateOf<Long?>(null) }
                var darkTheme by remember { mutableStateOf(true) }
                var transparency by remember { mutableFloatStateOf(100f) }

                LaunchedEffect(Unit) {
                    notes = withContext(Dispatchers.IO) {
                        app.database.noteDao().getAllNotesSnapshot().filter { !it.note.isTrashed }
                    }
                    selectedId = notes.firstOrNull()?.note?.id
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        .systemBarsPadding()
                        .padding(20.dp)
                ) {
                    DotMatrixHeading(text = "WIDGET", fontSize = 28.sp)
                    Text(
                        text = "CONFIGURE SINGLE NOTE WIDGET",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.5.sp,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(16.dp))

                    NothingCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Dark Appearance", style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                            Switch(checked = darkTheme, onCheckedChange = { darkTheme = it })
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "BACKGROUND OPACITY: ${transparency.toInt()}%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.5.sp,
                            color = colors.textSecondary
                        )
                        Slider(
                            value = transparency,
                            onValueChange = { transparency = it },
                            valueRange = 30f..100f
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    Text("SELECT NOTE", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = colors.textMuted)
                    Spacer(Modifier.height(8.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notes, key = { it.note.id }) { n ->
                            val isSel = selectedId == n.note.id
                            NothingCard(
                                isSelected = isSel,
                                onClick = { selectedId = n.note.id },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (n.note.isLocked) "Locked Note" else n.note.title.ifBlank { "Untitled" },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSel) colors.accent else colors.textPrimary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            WidgetPrefs.setSingleNoteConfig(
                                this@SingleNoteWidgetConfigActivity,
                                appWidgetId,
                                selectedId ?: -1L,
                                darkTheme,
                                transparency.toInt()
                            )
                            val manager = AppWidgetManager.getInstance(this@SingleNoteWidgetConfigActivity)
                            SingleNoteWidgetProvider().onUpdate(
                                this@SingleNoteWidgetConfigActivity,
                                manager,
                                intArrayOf(appWidgetId)
                            )
                            val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            setResult(Activity.RESULT_OK, resultValue)
                            finish()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) {
                        Text("APPLY WIDGET", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
