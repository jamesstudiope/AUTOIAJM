package com.autoiajm.app.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.util.Base64
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.autoiajm.app.app
import com.autoiajm.app.data.remote.Content
import com.autoiajm.app.data.remote.GeminiException
import com.autoiajm.app.data.remote.InlineData
import com.autoiajm.app.data.remote.Part
import com.autoiajm.app.services.ScreenCaptureService
import com.autoiajm.app.ui.components.ErrorText
import com.autoiajm.app.ui.components.ModuleScaffold
import com.autoiajm.app.ui.components.Panel
import com.autoiajm.app.ui.components.rememberPermissionRequest
import com.autoiajm.app.ui.theme.TextPrimary
import com.autoiajm.app.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@Composable
fun VisionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivityResultRegistryOwner.current as? Activity
    val scope = rememberCoroutineScope()
    val capture by ScreenCaptureService.result.collectAsState()

    var question by rememberSaveable { mutableStateOf("Describe lo que hay en esta pantalla.") }
    var answer by remember(capture) { mutableStateOf<String?>(null) }
    var error by remember(capture) { mutableStateOf(capture?.error) }
    var analyzing by remember { mutableStateOf(false) }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenCaptureService.result.value = null
            ScreenCaptureService.start(context, result.resultCode, data)
            activity?.moveTaskToBack(true)
        } else {
            error = "No has dado permiso para capturar la pantalla."
        }
    }
    val startCapture = rememberPermissionRequest(required = null, includeNotifications = true) {
        val manager = context.getSystemService(MediaProjectionManager::class.java)
        consent.launch(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
            } else {
                manager.createScreenCaptureIntent()
            }
        )
    }

    ModuleScaffold("Visión de pantalla", onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Panel {
                Text(
                    "AUTOIAJM se ocultará y, a los ${ScreenCaptureService.DELAY_SECONDS} segundos, " +
                        "hará una sola captura. Ve a la pantalla que quieras analizar. " +
                        "La imagen se envía a Gemini solo cuando pulses «Analizar».",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Button(enabled = !analyzing, onClick = startCapture) {
                    Text(if (capture?.bitmap == null) "Capturar pantalla" else "Capturar otra vez")
                }
            }
            capture?.bitmap?.let { bitmap ->
                Image(
                    bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                    contentDescription = "Captura de pantalla",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Pregunta sobre la captura") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    enabled = question.isNotBlank() && !analyzing,
                    onClick = {
                        analyzing = true
                        error = null
                        answer = null
                        scope.launch {
                            try {
                                answer = context.app.gemini.generate(
                                    listOf(
                                        Content(
                                            listOf(
                                                Part(inlineData = InlineData("image/jpeg", bitmap.toJpegBase64())),
                                                Part(text = question.trim())
                                            ),
                                            "user"
                                        )
                                    ),
                                    system = "Responde en el idioma del usuario, en texto sin formato Markdown, " +
                                        "basándote en la captura de pantalla adjunta."
                                )
                            } catch (e: GeminiException) {
                                error = e.message
                            } finally {
                                analyzing = false
                            }
                        }
                    }
                ) { Text(if (analyzing) "Analizando…" else "Analizar") }
            }
            error?.let { ErrorText(it) }
            answer?.let {
                Panel { SelectionContainer { Text(it, color = TextPrimary) } }
            }
        }
    }
}

private suspend fun Bitmap.toJpegBase64(): String = withContext(Dispatchers.Default) {
    val bytes = ByteArrayOutputStream().also { compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
    Base64.encodeToString(bytes, Base64.NO_WRAP)
}
