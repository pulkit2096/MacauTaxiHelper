package com.macau.taxihelper

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class DriverCardActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val params = window.attributes
        params.screenBrightness = 1.0f
        window.attributes = params

        tts = TextToSpeech(this, this)

        val enName = intent.getStringExtra("name") ?: ""
        val zhName = intent.getStringExtra("zh") ?: ""
        val ptName = intent.getStringExtra("pt") ?: ""
        val taxiType = intent.getStringExtra("taxi") ?: ""
        val dropNote = intent.getStringExtra("note") ?: ""
        val isPhrase = intent.getBooleanExtra("isPhrase", false)

        setContent {
            DriverCardScreen(
                enName = enName,
                zhName = zhName,
                ptName = ptName,
                taxiType = taxiType,
                dropNote = dropNote,
                isPhrase = isPhrase,
                onSpeak = {
                    if (ttsReady) {
                        val spokenText = if (isPhrase) zhName else "唔該，去$zhName"
                        tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "macau_dest")
                    }
                },
                onClose = { finish() }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val res = tts?.setLanguage(Locale("zh", "HK"))
            ttsReady = res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
fun DriverCardScreen(
    enName: String,
    zhName: String,
    ptName: String,
    taxiType: String,
    dropNote: String,
    isPhrase: Boolean,
    onSpeak: () -> Unit,
    onClose: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp
    val isUnfoldedInnerScreen = screenHeightDp >= 520

    var themeMode by remember { mutableIntStateOf(0) }

    val bgColor = when (themeMode) {
        0 -> Color(0xFFFFD600)
        1 -> Color(0xFFFFFFFF)
        else -> Color(0xFF0A0A0A)
    }
    val fgColor = when (themeMode) {
        0 -> Color(0xFF0A0A0A)
        1 -> Color(0xFF0A0A0A)
        else -> Color(0xFFFFD600)
    }
    val subColor = when (themeMode) {
        0 -> Color(0xFF262626)
        1 -> Color(0xFF334155)
        else -> Color(0xFFE2E8F0)
    }

    val baseScale = if (isUnfoldedInnerScreen) 1.38f else (screenWidthDp / 800f).coerceIn(0.85f, 1.15f)
    val rawFontSp = when {
        zhName.length <= 6 -> 84f
        zhName.length <= 10 -> 68f
        zhName.length <= 15 -> 54f
        else -> 44f
    } * baseScale

    val dynamicFontSize = rawFontSp.sp
    val dynamicLineHeight = (rawFontSp * 1.12f).sp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
            .padding(
                horizontal = if (isUnfoldedInnerScreen) 32.dp else 20.dp,
                vertical = if (isUnfoldedInnerScreen) 20.dp else 10.dp
            ),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = fgColor, contentColor = bgColor),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "← Back",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = if (isUnfoldedInnerScreen) 16.sp else 14.sp
                )
            }

            Text(
                text = if (isPhrase) enName else "$enName  ·  $taxiType",
                fontSize = if (isUnfoldedInnerScreen) 18.sp else 14.sp,
                fontWeight = FontWeight.Bold,
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                textAlign = TextAlign.Center
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { themeMode = (themeMode + 1) % 3 },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = when (themeMode) {
                            0 -> "Yellow"
                            1 -> "White"
                            else -> "Dark"
                        },
                        color = fgColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isUnfoldedInnerScreen) 15.sp else 13.sp
                    )
                }

                Button(
                    onClick = onSpeak,
                    colors = ButtonDefaults.buttonColors(containerColor = fgColor, contentColor = bgColor),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "🔊 Speak",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isUnfoldedInnerScreen) 16.sp else 14.sp
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isPhrase) {
                Text(
                    text = "唔該，我想去：",
                    fontSize = if (isUnfoldedInnerScreen) 24.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = subColor
                )
                Spacer(modifier = Modifier.height(if (isUnfoldedInnerScreen) 8.dp else 4.dp))
            }
            Text(
                text = zhName,
                fontSize = dynamicFontSize,
                lineHeight = dynamicLineHeight,
                fontWeight = FontWeight.Black,
                color = fgColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (ptName.isNotBlank()) {
                Spacer(modifier = Modifier.height(if (isUnfoldedInnerScreen) 10.dp else 4.dp))
                Text(
                    text = ptName,
                    fontSize = if (isUnfoldedInnerScreen) 18.sp else 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = subColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (dropNote.isNotBlank()) {
            Surface(
                color = fgColor.copy(alpha = 0.12f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = dropNote,
                    modifier = Modifier.padding(
                        horizontal = if (isUnfoldedInnerScreen) 24.dp else 16.dp,
                        vertical = if (isUnfoldedInnerScreen) 10.dp else 7.dp
                    ),
                    fontSize = if (isUnfoldedInnerScreen) 22.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
