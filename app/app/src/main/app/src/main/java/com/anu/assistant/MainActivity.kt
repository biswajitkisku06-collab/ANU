
package com.anu.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.util.Locale

data class AppEntry(
    val name: String,
    val packageName: String
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            AnuApp()
        }
    }
}

@Composable
fun AnuApp() {

    val context = LocalContext.current
    val activity = context as ComponentActivity

    val preferences = remember {
        context.getSharedPreferences(
            "anu_settings",
            android.content.Context.MODE_PRIVATE
        )
    }

    var setupDone by remember {
        mutableStateOf(
            preferences.getBoolean("setup_done", false)
        )
    }

    var setupStep by remember {
        mutableIntStateOf(0)
    }

    var setupMessage by remember {
        mutableStateOf("")
    }

    var phoneNumber by remember { mutableStateOf("") }
    var smsMessage by remember { mutableStateOf("") }
    var voiceText by remember { mutableStateOf("") }
    var appSearch by remember { mutableStateOf("") }

    var apps by remember {
        mutableStateOf(emptyList<AppEntry>())
    }

    var isSpeaking by remember {
        mutableStateOf(false)
    }

    val scope = rememberCoroutineScope()

    fun finishSetup() {
        preferences.edit()
            .putBoolean("setup_done", true)
            .apply()

        setupDone = true
    }

    val microphoneLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                setupStep = 1
                setupMessage = "Microphone অনুমতি পাওয়া গেছে।"
            } else {
                setupMessage =
                    "Voice ব্যবহারের জন্য Microphone অনুমতি প্রয়োজন। আবার চেষ্টা করো।"
            }
        }

    val notificationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            setupMessage = if (granted) {
                "Notification অনুমতি পাওয়া গেছে।"
            } else {
                "Notification অনুমতি দেওয়া হয়নি। পরে Settings থেকে চালু করা যাবে।"
            }

            finishSetup()
        }

    val speechLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == ComponentActivity.RESULT_OK) {

                val spokenText = result.data
                    ?.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS
                    )
                    ?.firstOrNull()

                if (!spokenText.isNullOrBlank()) {
                    voiceText = spokenText
                }
            }
        }

    fun startSpeechRecognition() {

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!granted) {
            Toast.makeText(
                context,
                "আগে Microphone permission দাও",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    "bn-IN"
                )

                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    "ANU-কে কিছু বলো"
                )
            }

            speechLauncher.launch(intent)

        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Speech Recognition পাওয়া যাচ্ছে না",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun openCall() {

        if (phoneNumber.isBlank()) {
            Toast.makeText(
                context,
                "ফোন নম্বর লেখো",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {
            val intent = Intent(
                Intent.ACTION_DIAL,
                Uri.parse("tel:${Uri.encode(phoneNumber)}")
            )

            context.startActivity(intent)

        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Dialer খোলা যায়নি",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun openSms() {

        if (phoneNumber.isBlank() || smsMessage.isBlank()) {
            Toast.makeText(
                context,
                "নম্বর ও মেসেজ দুটোই লেখো",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {

            val intent = Intent(
                Intent.ACTION_SENDTO,
                Uri.parse("smsto:${Uri.encode(phoneNumber)}")
            ).apply {
                putExtra("sms_body", smsMessage)
            }

            context.startActivity(intent)

        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Messaging App খোলা যায়নি",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun loadApps() {

        val launcherIntent = Intent(
            Intent.ACTION_MAIN
        ).addCategory(
            Intent.CATEGORY_LAUNCHER
        )

        apps = context.packageManager
            .queryIntentActivities(launcherIntent, 0)
            .map {
                AppEntry(
                    name = it.loadLabel(
                        context.packageManager
                    ).toString(),
                    packageName = it.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    fun launchApp(packageName: String) {

        try {

            val intent = context.packageManager
                .getLaunchIntentForPackage(packageName)

            if (intent != null) {
                context.startActivity(intent)
            } else {
                Toast.makeText(
                    context,
                    "অ্যাপটি খোলা যাচ্ছে না",
                    Toast.LENGTH_SHORT
                ).show()
            }

        } catch (e: Exception) {
            Toast.makeText(
                context,
                "অ্যাপ খোলার সমস্যা হয়েছে",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    if (!setupDone) {

        SetupScreen(
            step = setupStep,
            message = setupMessage,

            onMicrophone = {

                val alreadyGranted =
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED

                if (alreadyGranted) {
                    setupStep = 1
                } else {
                    microphoneLauncher.launch(
                        Manifest.permission.RECORD_AUDIO
                    )
                }
            },

            onNotification = {

                if (Build.VERSION.SDK_INT >= 33) {

                    notificationLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS
                    )

                } else {
                    finishSetup()
                }
            },

            onSkipNotification = {
                finishSetup()
            }
        )

        return
    }

    MaterialTheme {

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0B1020)
        ) {

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {

                item {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Column {
                            Text(
                                "ANU",
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "Personal AI Assistant",
                                color = Color.LightGray,
                                fontSize = 13.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    Color(0xFF293A68),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("A", color = Color.White, fontSize = 24.sp)
                        }
                    }
                }

                item {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(165.dp)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF283D82),
                                        Color(0xFF713B86)
                                    )
                                ),
                                RoundedCornerShape(24.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {

                            Text(
                                "ANU",
                                fontSize = 38.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "আমি তোমার কথা শুনতে প্রস্তুত।",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                item {
                    Text(
                        "VOICE ASSISTANT",
                        color = Color(0xFF9CAFEF),
                        fontWeight = FontWeight.Bold
                    )
                }

                item {

                    OutlinedTextField(
                        value = voiceText,
                        onValueChange = { voiceText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("ANU-কে কিছু বলো") },
                        placeholder = {
                            Text("বাংলায় কিছু লিখতে পারো")
                        },
                        minLines = 2
                    )
                }

                item {

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {

                        Button(
                            onClick = {
                                startSpeechRecognition()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🎙 কথা বলো")
                        }

                        Button(
                            enabled = voiceText.isNotBlank() && !isSpeaking,
                            onClick = {

                                scope.launch {

                                    try {

                                        isSpeaking = true

                                        val audioFile =
                                            AnuVoiceClient.generateVoice(
                                                context,
                                                voiceText
                                            )

                                        withContext(
                                            kotlinx.coroutines.Dispatchers.Main
                                        ) {

                                            MediaPlayer().apply {

                                                setDataSource(
                                                    audioFile.absolutePath
                                                )

                                                setOnCompletionListener {
                                                    it.release()
                                                    isSpeaking = false
                                                    audioFile.delete()
                                                }

                                                setOnErrorListener {
                                                        player, _, _ ->

                                                    player.release()
                                                    isSpeaking = false
                                                    audioFile.delete()
                                                    true
                                                }

                                                prepare()
                                                start()
                                            }
                                        }

                                    } catch (e: Exception) {

                                        isSpeaking = false

                                        Toast.makeText(
                                            context,
                                            "Voice Error: ${e.message}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (isSpeaking) "বলছে..." else "🔊 শোনাও"
                            )
                        }
                    }
                }

                item {
                    HorizontalDivider(color = Color.DarkGray)
                    Text(
                        "PHONE CONTROL",
                        color = Color(0xFF9CAFEF),
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    Text(
                        "কল করার ব্যবস্থা",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = {
                            phoneNumber = it.filter { c ->
                                c.isDigit() || c == '+'
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("ফোন নম্বর") }
                    )

                    Button(
                        onClick = { openCall() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📞 Dialer খোলো")
                    }
                }

                item {

                    Text(
                        "SMS পাঠানোর ব্যবস্থা",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = smsMessage,
                        onValueChange = { smsMessage = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("মেসেজ লেখো") },
                        minLines = 2
                    )

                    Button(
                        onClick = { openSms() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("✉ SMS App খোলো")
                    }
                }

                item {

                    HorizontalDivider(color = Color.DarkGray)

                    Text(
                        "APPLICATION LAUNCHER",
                        color = Color(0xFF9CAFEF),
                        fontWeight = FontWeight.Bold
                    )

                    Button(
                        onClick = { loadApps() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Installed Apps দেখাও")
                    }

                    OutlinedTextField(
                        value = appSearch,
                        onValueChange = { appSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("অ্যাপ খুঁজুন") }
                    )
                }

                items(
                    apps.filter {
                        it.name.contains(
                            appSearch,
                            ignoreCase = true
                        )
                    }
                ) { app ->

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            launchApp(app.packageName)
                        },
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF1B2540)
                        )
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Text(
                                app.name,
                                color = Color.White,
                                fontWeight = FontWeight.Medium
                            )

                            Spacer(Modifier.weight(1f))

                            Text(
                                "OPEN →",
                                color = Color(0xFF9CAFEF)
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(20.dp))

                    Text(
                        "ANU Version 1.0",
                        color = Color.Gray,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun SetupScreen(
    step: Int,
    message: String,
    onMicrophone: () -> Unit,
    onNotification: () -> Unit,
    onSkipNotification: () -> Unit
) {

    MaterialTheme {

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0B1020)
        ) {

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(25.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {

                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF4158D0),
                                    Color(0xFFC850C0)
                                )
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {

                    Text(
                        "A",
                        color = Color.White,
                        fontSize = 55.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(25.dp))

                Text(
                    "Welcome to ANU",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    "Let's set up your personal assistant.",
                    color = Color.LightGray
                )

                Spacer(Modifier.height(35.dp))

                if (step == 0) {

                    Text(
                        "STEP 1 OF 2",
                        color = Color(0xFF9CAFEF)
                    )

                    Spacer(Modifier.height(15.dp))

                    Text(
                        "Microphone Permission",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "ANU-কে কথা বলে নির্দেশ দিতে Microphone প্রয়োজন।",
                        color = Color.LightGray
                    )

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = onMicrophone,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Allow Microphone")
                    }

                } else {

                    Text(
                        "STEP 2 OF 2",
                        color = Color(0xFF9CAFEF)
                    )

                    Spacer(Modifier.height(15.dp))

                    Text(
                        "Notification Permission",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "পরবর্তী ভার্সনে অনুমোদিত Notification পড়ার জন্য এই অনুমতি কাজে লাগবে।",
                        color = Color.LightGray
                    )

                    Spacer(Modifier.height(20.dp))

                    Button(
                        onClick = onNotification,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Allow Notifications")
                    }

                    TextButton(
                        onClick = onSkipNotification
                    ) {
                        Text("এখন নয়")
                    }
                }

                Spacer(Modifier.height(20.dp))

                if (message.isNotBlank()) {
                    Text(
                        message,
                        color = Color(0xFF9CAFEF),
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
