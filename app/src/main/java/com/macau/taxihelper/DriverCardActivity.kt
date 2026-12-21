package com.macau.taxihelper

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class DriverCardActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var canSpeak = false
    private var isCantonese = false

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
        val isMine = intent.getBooleanExtra("isMine", false)

        val spokenText = when {
            isPhrase -> zhName
            !isMine && (dropNote.startsWith("唔") || dropNote.startsWith("請")) -> dropNote
            else -> "唔該，去" + zhName.replace("（", "，").replace("）", "，").replace("/", "，")
        }

        setContent {
            DriverCardScreen(
                enName = enName,
                zhName = zhName,
                ptName = ptName,
                taxiType = taxiType,
                dropNote = dropNote,
                isPhrase = isPhrase,
                onSpeak = { speak(spokenText) },
                onClose = { finish() }
            )
        }
    }

    private fun speak(text: String) {
        if (!canSpeak) {
            showMessage("No Chinese voice on this phone. In Settings, search for Text-to-speech and install Cantonese (Hong Kong).")
            return
        }
        if (!isCantonese) {
            showMessage("Speaking Mandarin: no Cantonese voice is installed on this phone.")
        }
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "destination")
    }

    private fun showMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) return
        // Voice engines name Hong Kong Cantonese either yue-HK or zh-HK. A result below
        // LANG_COUNTRY_AVAILABLE means the engine would fall back to another Chinese voice.
        isCantonese = engine.setLanguage(Locale("yue", "HK")) >= TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            engine.setLanguage(Locale("zh", "HK")) >= TextToSpeech.LANG_COUNTRY_AVAILABLE
        canSpeak = isCantonese || engine.setLanguage(Locale("zh", "CN")) >= TextToSpeech.LANG_AVAILABLE
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

private fun bigStyle(size: Float): TextStyle = TextStyle(
    fontSize = size.sp,
    lineHeight = (size * 1.14f).sp,
    fontWeight = FontWeight.Black,
    textAlign = TextAlign.Center
)

private fun smallStyle(size: Float): TextStyle = TextStyle(
    fontSize = size.sp,
    lineHeight = (size * 1.2f).sp,
    fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center
)

private fun detailSize(mainSize: Float): Float = maxOf(16f, mainSize * 0.74f)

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
    val isLargeScreen = LocalConfiguration.current.screenHeightDp >= 520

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

    val parts = if (isPhrase) Pair(zhName, "") else splitZh(zhName)
    val mainText = parts.first
    val detailText = parts.second
    val promptText = if (isPhrase) "" else "唔該，我想去："
    val promptStyle = smallStyle(if (isLargeScreen) 26f else 18f)
    val ptStyle = smallStyle(if (isLargeScreen) 18f else 13f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .safeDrawingPadding()
            .padding(
                horizontal = if (isLargeScreen) 32.dp else 20.dp,
                vertical = if (isLargeScreen) 20.dp else 10.dp
            ),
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
                    fontSize = if (isLargeScreen) 16.sp else 14.sp
                )
            }

            Text(
                text = if (isPhrase) enName else "$enName  ·  $taxiType",
                fontSize = if (isLargeScreen) 18.sp else 14.sp,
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
                        fontSize = if (isLargeScreen) 15.sp else 13.sp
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
                        fontSize = if (isLargeScreen) 16.sp else 14.sp
                    )
                }
            }
        }

        // Picks the largest text that fits this screen, so an address is never cut off.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val measurer = rememberTextMeasurer()
            val density = LocalDensity.current
            val maxWidthPx = constraints.maxWidth
            val maxHeightPx = constraints.maxHeight
            val mainSize = remember(maxWidthPx, maxHeightPx, density, mainText, detailText, ptName, isPhrase) {
                fun heightOf(text: String, style: TextStyle): Int =
                    if (text.isBlank()) 0
                    else measurer.measure(
                        text = AnnotatedString(text),
                        style = style,
                        constraints = Constraints(maxWidth = maxWidthPx)
                    ).size.height

                val fixedHeight = heightOf(promptText, promptStyle) + heightOf(ptName, ptStyle)
                var size = 130f
                while (size > 20f) {
                    val total = fixedHeight + heightOf(mainText, bigStyle(size)) + heightOf(detailText, bigStyle(detailSize(size)))
                    if (total <= maxHeightPx) break
                    size -= 2f
                }
                size
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (promptText.isNotBlank()) {
                    Text(text = promptText, color = subColor, style = promptStyle)
                }
                Text(text = mainText, color = fgColor, style = bigStyle(mainSize))
                if (detailText.isNotBlank()) {
                    Text(text = detailText, color = fgColor, style = bigStyle(detailSize(mainSize)))
                }
                if (ptName.isNotBlank()) {
                    Text(text = ptName, color = subColor, style = ptStyle)
                }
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
                        horizontal = if (isLargeScreen) 24.dp else 16.dp,
                        vertical = if (isLargeScreen) 10.dp else 7.dp
                    ),
                    fontSize = if (isLargeScreen) 22.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
