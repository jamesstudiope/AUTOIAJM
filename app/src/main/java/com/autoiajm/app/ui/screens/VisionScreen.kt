package com.autoiajm.app.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.autoiajm.app.asistente.AsistenteViewModel
import com.autoiajm.app.data.remote.ErrorGemini
import com.autoiajm.app.ui.theme.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun VisionScreen(asistente: AsistenteViewModel) {
    val context = LocalContext.current
    val alcance = rememberCoroutineScope()
    var origen by rememberSaveable { mutableStateOf<Uri?>(null) }
    var toma by rememberSaveable { mutableIntStateOf(0) } // La foto nueva usa el mismo archivo: esto avisa del cambio.
    var imagen by remember { mutableStateOf<Bitmap?>(null) }
    var pregunta by rememberSaveable { mutableStateOf("") }
    var respuesta by rememberSaveable { mutableStateOf("") }
    var mirando by remember { mutableStateOf(false) }

    fun nueva(uri: Uri) {
        origen = uri
        toma++
        respuesta = ""
    }

    LaunchedEffect(origen, toma) {
        val uri = origen ?: return@LaunchedEffect
        imagen = withContext(Dispatchers.IO) { abrirImagen(context, uri) }
        if (imagen == null) respuesta = "No se pudo abrir esa imagen."
    }

    val foto = remember { archivoDeFoto(context) }
    val camara = rememberLauncherForActivityResult(TakePicture()) { tomada -> if (tomada) nueva(foto) }
    val galeria = rememberLauncherForActivityResult(PickVisualMedia()) { uri -> if (uri != null) nueva(uri) }

    fun preguntar(texto: String) {
        val mapa = imagen ?: return
        if (mirando || texto.isBlank()) return
        mirando = true
        respuesta = ""
        alcance.launch {
            respuesta = try {
                asistente.mirar(withContext(Dispatchers.Default) { comoJpeg(mapa) }, texto.trim())
            } catch (e: ErrorGemini) {
                e.message.orEmpty()
            } finally {
                mirando = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Detalle("Toma una foto o elige una imagen y pregúntame sobre ella. También sirve una captura de pantalla.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Origen("Cámara", Icons.Default.PhotoCamera) {
                try {
                    camara.launch(foto)
                } catch (_: ActivityNotFoundException) {
                    respuesta = "No encontré la cámara en tu celular."
                }
            }
            Origen("Galería", Icons.Default.PhotoLibrary) {
                galeria.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            }
        }
        imagen?.let { mapa ->
            Image(
                mapa.asImageBitmap(),
                "Imagen elegida",
                Modifier.align(Alignment.CenterHorizontally).heightIn(max = 300.dp).clip(RoundedCornerShape(16.dp))
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                listOf("¿Qué es esto?", "Lee el texto", "Tradúcelo al español").forEach {
                    SuggestionChip(onClick = { preguntar(it) }, label = { Text(it) }, enabled = !mirando)
                }
            }
            CasillaDeMensaje(
                texto = pregunta,
                alCambiar = { pregunta = it },
                alEnviar = {
                    preguntar(pregunta)
                    pregunta = ""
                },
                ayuda = "Pregunta sobre la imagen",
                activa = !mirando
            )
        }
        if (mirando) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (respuesta.isNotEmpty()) Tarjeta(Modifier.fillMaxWidth()) {
            SelectionContainer { Text(respuesta) }
        }
    }
}

@Composable
private fun RowScope.Origen(
    nombre: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    alTocar: () -> Unit
) = Button(alTocar, Modifier.weight(1f)) {
    Icon(icono, contentDescription = null)
    Spacer(Modifier.width(8.dp))
    Text(nombre, maxLines = 1)
}

private fun archivoDeFoto(context: Context): Uri {
    val carpeta = File(context.cacheDir, "fotos").apply { mkdirs() }
    return FileProvider.getUriForFile(context, "${context.packageName}.fotos", File(carpeta, "foto.jpg"))
}

/** Achica la imagen: así se envía rápido y gasta pocos datos. */
private fun abrirImagen(context: Context, uri: Uri): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decodificador, datos, _ ->
        decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val lado = maxOf(datos.size.width, datos.size.height)
        if (lado > LADO_MAXIMO) {
            val escala = LADO_MAXIMO.toFloat() / lado
            decodificador.setTargetSize(
                (datos.size.width * escala).toInt().coerceAtLeast(1),
                (datos.size.height * escala).toInt().coerceAtLeast(1)
            )
        }
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null // El permiso de la galería vence si Android cerró la app.
}

private fun comoJpeg(mapa: Bitmap) =
    ByteArrayOutputStream().also { mapa.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()

private const val LADO_MAXIMO = 1280
