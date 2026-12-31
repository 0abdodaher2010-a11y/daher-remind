package com.daher.remind

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.daher.remind.alarm.AlarmScheduler
import com.daher.remind.alarm.ReminderNotifications
import com.daher.remind.data.RemindDatabase
import com.daher.remind.data.Reminder
import com.daher.remind.data.SettingsRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private val DaherRed = Color(0xFFE53935)
private val Ink = Color(0xFF0B0B0C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderNotifications.createChannels(this)
        val dao = RemindDatabase.get(this).reminders()
        val settings = SettingsRepository(this)
        setContent {
            val all by dao.observeAll().collectAsState(initial = emptyList())
            val preferences by settings.settings.collectAsState(
                initial = com.daher.remind.data.UserSettings()
            )
            DaherTheme(preferences.darkTheme) {
                ReminderHome(
                    reminders = all,
                    settings = preferences,
                    settingsRepository = settings,
                    onSave = { reminder ->
                        lifecycleScope.launch {
                            val id = dao.upsert(reminder).toInt()
                            val saved = reminder.copy(id = if (reminder.id == 0) id else reminder.id)
                            AlarmScheduler.cancel(this@MainActivity, saved.id)
                            if (saved.enabled && !saved.completed) {
                                AlarmScheduler.scheduleMain(this@MainActivity, saved)
                            }
                        }
                    },
                    onComplete = { reminder, complete ->
                        lifecycleScope.launch {
                            dao.setCompleted(reminder.id, complete, enabled = !complete)
                            if (complete) {
                                AlarmScheduler.cancel(this@MainActivity, reminder.id)
                                ReminderNotifications.cancel(this@MainActivity, reminder.id)
                                com.daher.remind.alarm.AlertAudioService.stopIfCurrent(this@MainActivity, reminder.id)
                            } else {
                                AlarmScheduler.scheduleMain(this@MainActivity, reminder.copy(completed = false, enabled = true))
                            }
                        }
                    },
                    onToggle = { reminder, enabled ->
                        lifecycleScope.launch {
                            dao.setEnabled(reminder.id, enabled)
                            if (enabled && !reminder.completed) AlarmScheduler.scheduleMain(this@MainActivity, reminder)
                            else {
                                AlarmScheduler.cancel(this@MainActivity, reminder.id)
                                ReminderNotifications.cancel(this@MainActivity, reminder.id)
                                com.daher.remind.alarm.AlertAudioService.stopIfCurrent(this@MainActivity, reminder.id)
                            }
                        }
                    },
                    onDelete = { reminder ->
                        lifecycleScope.launch {
                            dao.delete(reminder.id)
                            AlarmScheduler.cancel(this@MainActivity, reminder.id)
                            ReminderNotifications.cancel(this@MainActivity, reminder.id)
                            com.daher.remind.alarm.AlertAudioService.stopIfCurrent(this@MainActivity, reminder.id)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DaherTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) {
        androidx.compose.material3.darkColorScheme(
            primary = DaherRed,
            secondary = Color(0xFFBDBDBD),
            background = Ink,
            surface = Color(0xFF171719),
            onBackground = Color.White,
            onSurface = Color.White
        )
    } else {
        androidx.compose.material3.lightColorScheme(primary = DaherRed)
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderHome(
    reminders: List<Reminder>,
    settings: com.daher.remind.data.UserSettings,
    settingsRepository: SettingsRepository,
    onSave: (Reminder) -> Unit,
    onComplete: (Reminder, Boolean) -> Unit,
    onToggle: (Reminder, Boolean) -> Unit,
    onDelete: (Reminder) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ar = settings.language == "ar"
    var page by remember { mutableStateOf("today") }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var creating by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showNotificationRationale by remember { mutableStateOf(false) }
    val active = reminders.filter { !it.completed && it.enabled }
    val nearest = active.minByOrNull { it.triggerAtMillis }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowMillis = System.currentTimeMillis()
        }
    }
    val visible = when (page) {
        "done" -> reminders.filter { it.completed }
        "all" -> reminders.filterNot { it.completed }
        else -> reminders.filter { !it.completed && isToday(it.triggerAtMillis) }
    }.filter { it.title.contains(query, ignoreCase = true) }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalLayoutDirection provides if (ar) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("DAHER REMIND", fontWeight = FontWeight.Black)
                        Text(if (ar) "تذكيراتك، في وقتها" else "Your day, on time", style = MaterialTheme.typography.labelSmall)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                actions = {
                    IconButton(onClick = { page = if (page == "settings") "today" else "settings" }) {
                        Icon(Icons.Default.Alarm, contentDescription = if (ar) "الإعدادات" else "Settings")
                    }
                }
            )
        },
        floatingActionButton = {
            if (page != "settings") FloatingActionButton(
                onClick = { creating = true },
                containerColor = DaherRed,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = if (ar) "إضافة تذكير" else "Add reminder")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (page == "settings") {
                SettingsPanel(settings, settingsRepository)
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (ar) greeting() else "Welcome back", style = MaterialTheme.typography.titleMedium)
                        Text(DateFormat.getDateInstance(DateFormat.FULL).format(Date()), color = MaterialTheme.colorScheme.secondary)
                        Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(nowMillis)), color = MaterialTheme.colorScheme.secondary)
                        Text(
                            if (nearest == null) {
                                if (ar) "لا توجد تذكيرات قادمة" else "Nothing coming up"
                            } else {
                                (if (ar) "الأقرب: " else "Next: ") +
                                    nearest.title + " · " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(nearest.triggerAtMillis))
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (ar) "لديك ${active.size} تذكير نشط" else "${active.size} active reminders",
                            color = DaherRed,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    OutlinedButton(
                        onClick = { showNotificationRationale = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null)
                        Text(if (ar) "السماح بالإشعارات لضمان ظهور التنبيه" else "Allow notifications for visible alerts")
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text(if (ar) "ابحث عن مهمة" else "Search reminders") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("today" to pair("اليوم", "Today", ar), "all" to pair("الكل", "All", ar), "done" to pair("المكتملة", "Done", ar))
                        .forEach { (key, title) ->
                            FilterChip(selected = page == key, onClick = { page = key }, label = { Text(title) })
                        }
                }
                if (visible.isEmpty()) {
                    Text(
                        if (ar) "لا توجد مهام هنا. أضف تذكيرك الأول." else "No reminders here. Add your first one.",
                        modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.secondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(visible, key = { it.id }) { reminder ->
                            ReminderCard(
                                reminder, ar,
                                onEdit = { editing = reminder },
                                onComplete = { onComplete(reminder, !reminder.completed) },
                                onToggle = { onToggle(reminder, it) },
                                onDelete = { onDelete(reminder) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        ReminderEditor(
            initial = editing,
            defaultInterval = settings.defaultInterval,
            ar = ar,
            onDismiss = { creating = false; editing = null },
            onSave = {
                onSave(it)
                creating = false
                editing = null
            }
        )
    }
    if (showNotificationRationale) {
        AlertDialog(
            onDismissRequest = { showNotificationRationale = false },
            title = { Text(pair("السماح بالإشعارات", "Allow notifications", ar)) },
            text = {
                Text(
                    pair(
                        "يحتاج DAHER REMIND إلى الإشعارات لعرض اسم المهمة وأزرار الإنجاز والتأجيل عند موعدها.",
                        "DAHER REMIND uses notifications to show the task name and the Done/Snooze actions when it's due.",
                        ar
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showNotificationRationale = false
                    (context as? ComponentActivity)?.requestPermissions(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS), 204
                    )
                }) { Text(pair("متابعة", "Continue", ar), color = DaherRed) }
            },
            dismissButton = {
                TextButton(onClick = { showNotificationRationale = false }) {
                    Text(pair("ليس الآن", "Not now", ar))
                }
            }
        )
    }
    }
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    ar: Boolean,
    onEdit: () -> Unit,
    onComplete: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(reminder.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(reminder.triggerAtMillis)),
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (reminder.completed) {
                    Text(if (ar) "مكتملة" else "Done", color = DaherRed, fontWeight = FontWeight.Bold)
                } else {
                    Switch(checked = reminder.enabled, onCheckedChange = onToggle)
                }
            }
            if (reminder.description.isNotBlank()) Text(reminder.description, style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    reminder.category.ifBlank { if (ar) "شخصي" else "Personal" } +
                        " · " + (if (ar) "الأولوية " else "Priority ") + reminder.priority +
                        " · " + (if (reminder.repeatIntervalMinutes == 0) {
                            if (ar) "تنبيه واحد" else "Single alert"
                        } else {
                            if (ar) "تكرار كل ${reminder.repeatIntervalMinutes} د" else "Repeats every ${reminder.repeatIntervalMinutes} min"
                        }),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelMedium
                )
                IconButton(onClick = onComplete) {
                    Icon(Icons.Default.Check, contentDescription = if (ar) "تم الإنجاز" else "Complete", tint = DaherRed)
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = if (ar) "تعديل" else "Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = if (ar) "حذف" else "Delete")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderEditor(
    initial: Reminder?,
    defaultInterval: Int,
    ar: Boolean,
    onDismiss: () -> Unit,
    onSave: (Reminder) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var category by remember { mutableStateOf(initial?.category.orEmpty()) }
    var whenMillis by remember { mutableStateOf(initial?.triggerAtMillis ?: System.currentTimeMillis() + 60 * 60_000L) }
    var interval by remember { mutableIntStateOf(initial?.repeatIntervalMinutes ?: defaultInterval) }
    var maxRingsText by remember { mutableStateOf(initial?.maxRings?.toString() ?: "0") }
    var daysMask by remember { mutableIntStateOf(initial?.repeatDaysMask ?: 0) }
    var priority by remember { mutableIntStateOf(initial?.priority ?: 1) }
    var volume by remember { mutableStateOf(initial?.volume ?: 1f) }
    var soundUri by remember { mutableStateOf(initial?.soundUri.orEmpty()) }
    var error by remember { mutableStateOf(false) }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            soundUri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.toString().orEmpty()
        }
    }
    val calendar = Calendar.getInstance().apply { timeInMillis = whenMillis }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) pair("تذكير جديد", "New reminder", ar) else pair("تعديل التذكير", "Edit reminder", ar)) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(title, { title = it; error = false }, label = { Text(pair("اسم المهمة *", "Task name *", ar)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text(pair("الوصف (اختياري)", "Description (optional)", ar)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(category, { category = it }, label = { Text(pair("التصنيف", "Category", ar)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            DatePickerDialog(
                                context,
                                { _, year, month, day ->
                                    val c = Calendar.getInstance().apply { timeInMillis = whenMillis }
                                    c.set(year, month, day)
                                    whenMillis = c.timeInMillis
                                },
                                calendar.get(Calendar.YEAR),
                                calendar.get(Calendar.MONTH),
                                calendar.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(whenMillis))) }
                    OutlinedButton(
                        onClick = {
                            val c = Calendar.getInstance().apply { timeInMillis = whenMillis }
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    c.set(Calendar.HOUR_OF_DAY, hour)
                                    c.set(Calendar.MINUTE, minute)
                                    c.set(Calendar.SECOND, 0)
                                    whenMillis = c.timeInMillis
                                },
                                c.get(Calendar.HOUR_OF_DAY),
                                c.get(Calendar.MINUTE),
                                android.text.format.DateFormat.is24HourFormat(context)
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(whenMillis))) }
                }
                Text(pair("تكرار التنبيه", "Repeat alert", ar), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 1, 5, 10, 15).forEach { value ->
                        FilterChip(
                            selected = interval == value,
                            onClick = { interval = value },
                            label = { Text(if (value == 0) pair("مرة", "Once", ar) else "${value}m") }
                        )
                    }
                }
                OutlinedTextField(
                    value = maxRingsText,
                    onValueChange = { if (it.all(Char::isDigit)) maxRingsText = it },
                    label = { Text(pair("عدد التنبيهات (0 = حتى التفاعل)", "Alert count (0 = until action)", ar)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(pair("تكرار أسبوعي (اختياري)", "Weekly repeat (optional)", ar), fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val names = if (ar) listOf("ح", "ن", "ث", "ر", "خ", "ج", "س") else listOf("S", "M", "T", "W", "T", "F", "S")
                    (0..6).forEach { index ->
                        FilterChip(
                            selected = daysMask and (1 shl index) != 0,
                            onClick = { daysMask = daysMask xor (1 shl index) },
                            label = { Text(names[index]) }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(pair("الأولوية", "Priority", ar), modifier = Modifier.weight(1f))
                    (1..3).forEach { value ->
                        FilterChip(selected = priority == value, onClick = { priority = value }, label = { Text(value.toString()) })
                    }
                }
                Text(pair("مستوى صوت التطبيق ${(volume * 100).toInt()}%", "App alert volume ${(volume * 100).toInt()}%", ar))
                Slider(value = volume, onValueChange = { volume = it }, valueRange = 0.1f..1f)
                OutlinedButton(
                    onClick = {
                        ringtonePicker.launch(
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pair("نغمة التنبيه", "Alarm sound", ar))
                                .putExtra(
                                    RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                    soundUri.takeIf(String::isNotBlank)?.let(Uri::parse)
                                )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(pair("اختيار نغمة التنبيه", "Choose alarm sound", ar)) }
                if (error) Text(pair("أدخل اسم المهمة.", "Enter a task name.", ar), color = DaherRed)
                Text(
                    pair("مستوى الصوت يضبط صوت التنبيه داخل التطبيق فقط، ولا يغيّر صوت الجهاز أو يتجاوز عدم الإزعاج.", "Volume adjusts this app's playback only; it does not change device volume or bypass Do Not Disturb.", ar),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) {
                    error = true
                } else {
                    onSave(
                        Reminder(
                            id = initial?.id ?: 0,
                            title = title.trim(),
                            description = description.trim(),
                            category = category.trim(),
                            triggerAtMillis = whenMillis,
                            repeatIntervalMinutes = interval,
                            maxRings = maxRingsText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            repeatDaysMask = daysMask,
                            priority = priority,
                            soundUri = soundUri,
                            volume = volume
                        )
                    )
                }
            }) { Text(pair("حفظ", "Save", ar), color = DaherRed) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(pair("إلغاء", "Cancel", ar)) } }
    )
}

@Composable
private fun SettingsPanel(settings: com.daher.remind.data.UserSettings, repo: SettingsRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ar = settings.language == "ar"
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(pair("الإعدادات", "Settings", ar), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        SettingSwitch(pair("الوضع الداكن", "Dark theme", ar), settings.darkTheme) { scope.launch { repo.setDarkTheme(it) } }
        SettingSwitch(pair("الاهتزاز", "Vibration", ar), settings.vibration) { scope.launch { repo.setVibration(it) } }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(pair("اللغة", "Language", ar), modifier = Modifier.weight(1f))
            FilterChip(selected = ar, onClick = { scope.launch { repo.setLanguage("ar") } }, label = { Text("العربية") })
            FilterChip(selected = !ar, onClick = { scope.launch { repo.setLanguage("en") } }, label = { Text("English") })
        }
        Text(pair("التكرار الافتراضي", "Default repeat", ar), fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 5, 10, 15).forEach { n ->
                FilterChip(
                    selected = settings.defaultInterval == n,
                    onClick = { scope.launch { repo.setDefaultInterval(n) } },
                    label = { Text("${n}m") }
                )
            }
        }
        Divider()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Button(
                onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:${context.packageName}"))
                )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(pair("السماح بالتنبيهات الدقيقة", "Allow exact alarms", ar)) }
        }
        Text(
            pair(
                "تحتاج دقة الموعد إلى إذن التنبيه الدقيق من النظام. عند رفضه يستخدم التطبيق تنبيهًا غير دقيق وقد يتأخر. قد تقيّد إدارة البطارية لدى بعض الشركات التشغيل في الخلفية.",
                "Exact timing needs the system's alarm permission. If denied, reminders use inexact alarms and may be delayed. Some manufacturers' battery controls may restrict background delivery.",
                ar
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
        OutlinedButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(pair("إعدادات الإشعارات", "Notification settings", ar)) }
        if (Build.VERSION.SDK_INT >= 34) {
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                            .setData(Uri.parse("package:${context.packageName}"))
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(pair("السماح بملء الشاشة للتنبيه", "Allow full-screen alerts", ar)) }
        }
        Text("DAHER REMIND · 1.0.0", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun isToday(millis: Long): Boolean {
    val date = Calendar.getInstance().apply { timeInMillis = millis }
    return date.get(Calendar.YEAR) == Calendar.getInstance().get(Calendar.YEAR) &&
        date.get(Calendar.DAY_OF_YEAR) == Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
}

private fun greeting() = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 4..11 -> "صباح الخير"
    in 12..17 -> "مساء الخير"
    else -> "أهلاً بك"
}

private fun pair(arabic: String, english: String, ar: Boolean) = if (ar) arabic else english
