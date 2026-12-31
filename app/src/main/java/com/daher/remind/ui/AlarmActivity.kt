package com.daher.remind.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import com.daher.remind.alarm.AlarmScheduler
import com.daher.remind.alarm.AlertAudioService
import com.daher.remind.alarm.ReminderNotifications
import com.daher.remind.data.RemindDatabase
import com.daher.remind.data.SettingsRepository
import kotlinx.coroutines.flow.map
import java.text.DateFormat
import java.util.Date

class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, -1)
        val dao = RemindDatabase.get(this).reminders()
        val reminderFlow = dao.observeAll().map { reminders -> reminders.firstOrNull { it.id == id } }
        val settings = SettingsRepository(this)
        setContent {
            val reminder by reminderFlow.collectAsState(initial = null)
            val userSettings by settings.settings.collectAsState(initial = com.daher.remind.data.UserSettings())
            val ar = userSettings.language == "ar"
            CompositionLocalProvider(
                LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
            MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(primary = Color(0xFFE53935), background = Color(0xFF0B0B0C), surface = Color(0xFF171719))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B0B0C)) {
                    if (reminder == null) {
                        Text(if (ar) "تم إيقاف هذا التذكير" else "This reminder is no longer active", modifier = Modifier.padding(32.dp))
                    } else {
                        Column(
                            Modifier.fillMaxSize().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = Color(0xFFE53935),
                                modifier = Modifier.padding(bottom = 20.dp)
                            )
                            Text("DAHER REMIND", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black)
                            Text(
                                reminder!!.title,
                                modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                reminder!!.description.ifBlank { if (ar) "حان وقت تنفيذ مهمتك" else "It's time for your task" },
                                modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
                                color = Color.LightGray,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()),
                                color = Color.LightGray
                            )
                            Button(
                                onClick = {
                                    sendAction(reminder!!.id, ReminderNotifications.ACTION_COMPLETE)
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                            ) {
                                Text(if (ar) "تم الإنجاز" else "Done", modifier = Modifier.padding(8.dp), color = Color.White)
                            }
                            Text(if (ar) "تأجيل" else "Snooze", color = Color.LightGray, modifier = Modifier.padding(top = 20.dp, bottom = 8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 10, 15, 30).forEach { minutes ->
                                    OutlinedButton(
                                        onClick = {
                                            sendAction(reminder!!.id, ReminderNotifications.ACTION_SNOOZE, minutes)
                                            finish()
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("${minutes}m") }
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    AlertAudioService.stopIfCurrent(this@AlarmActivity, reminder!!.id)
                                    ReminderNotifications.cancel(this@AlarmActivity, reminder!!.id)
                                },
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                            ) { Text(if (ar) "إيقاف الصوت" else "Stop sound") }
                        }
                    }
                    }
                }
            }
        }
    }

    private fun sendAction(id: Int, action: String, minutes: Int = 0) {
        sendBroadcast(
            Intent(this, com.daher.remind.alarm.ReminderReceiver::class.java)
                .setAction(action)
                .putExtra(AlarmScheduler.EXTRA_ID, id)
                .putExtra(ReminderNotifications.EXTRA_SNOOZE_MINUTES, minutes)
        )
    }
}
