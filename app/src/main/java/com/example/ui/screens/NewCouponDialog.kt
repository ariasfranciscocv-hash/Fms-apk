package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.rememberAsyncImagePainter
import com.google.firebase.FirebaseException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun NewCouponDialog(
    onDismiss: () -> Unit,
    onGenerateCode: () -> String,
    onSaveCoupon: suspend (codigo: String, titulo: String, descuento: String, imagenUrl: String, fechaVencimiento: String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager: ClipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var titulo by remember { mutableStateOf("") }
    var descuento by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf(onGenerateCode()) }
    var fechaVencimiento by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorDialogMessage by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
        imageUri = uri
    }

    Dialog(onDismissRequest = { if (!isLoading) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Nuevo Cupón de Promoción",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF111111)
                )

                // Title field
                OutlinedTextField(
                    value = titulo,
                    onValueChange = { titulo = it },
                    label = { Text("Título o Descripción de Promoción") },
                    placeholder = { Text("Ej. 20% Desgaste en Frenos / Afinación") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading
                )

                // Discount value field
                OutlinedTextField(
                    value = descuento,
                    onValueChange = { descuento = it },
                    label = { Text("Valor del Descuento") },
                    placeholder = { Text("Ej. 20% OFF o $500 MXN") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading
                )

                // Optional expiration date field
                OutlinedTextField(
                    value = fechaVencimiento,
                    onValueChange = { fechaVencimiento = it },
                    label = { Text("Fecha de vencimiento (opcional)") },
                    placeholder = { Text("Ej. 31/12/2026") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("coupon_expiration_input"),
                    shape = RoundedCornerShape(8.dp),
                    enabled = !isLoading,
                    singleLine = true
                )

                // Code generation field
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Código Único del Cupón", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = codigo,
                            onValueChange = { codigo = it.uppercase() },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            enabled = !isLoading,
                            singleLine = true
                        )
                        IconButton(
                            onClick = { codigo = onGenerateCode() },
                            enabled = !isLoading
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Regenerar código", tint = Color(0xFFFF6600))
                        }
                        IconButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(codigo))
                                Toast.makeText(context, "Código copiado al portapapeles", Toast.LENGTH_SHORT).show()
                            },
                            enabled = !isLoading
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copiar código", tint = Color.Gray)
                        }
                    }
                }

                // Image picker & preview with visual badge
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Imagen Promocional", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Gray)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF5F5F7))
                            .border(1.dp, Color.LightGray, RoundedCornerShape(12.dp))
                            .clickable(enabled = !isLoading) { launcher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageUri != null) {
                            Image(
                                painter = rememberAsyncImagePainter(imageUri),
                                contentDescription = "Vista previa",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(8.dp)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Toca para seleccionar imagen", fontSize = 12.sp, color = Color.Gray)
                            }
                        }

                        // Visual badge at bottom center
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.75f))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Utiliza este cupón", fontSize = 10.sp, color = Color(0xFFFF6600), fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${descuento.ifBlank { "DESC" }} | Código: ${codigo.ifBlank { "--------" }}",
                                    fontSize = 13.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFFFF6600))
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isLoading
                    ) {
                        Text("Cancelar", color = Color.Gray)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (titulo.isBlank() || descuento.isBlank() || codigo.isBlank()) {
                                Toast.makeText(context, "Por favor completa el título, descuento y código", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isLoading = true
                            scope.launch {
                                try {
                                    onSaveCoupon(
                                        codigo,
                                        titulo,
                                        descuento,
                                        imageUri?.toString() ?: "",
                                        fechaVencimiento.trim()
                                    )
                                    Toast.makeText(context, "¡Cupón guardado exitosamente!", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: FirebaseFirestoreException) {
                                    errorDialogMessage = buildString {
                                        appendLine("Código de error: ${e.code}")
                                        appendLine()
                                        appendLine("Mensaje completo:")
                                        append(e.message ?: "(sin mensaje)")
                                    }
                                } catch (e: FirebaseException) {
                                    errorDialogMessage = buildString {
                                        appendLine("Error de Firebase (${e::class.java.simpleName})")
                                        appendLine()
                                        appendLine("Mensaje completo:")
                                        append(e.message ?: e.toString())
                                    }
                                } catch (e: Exception) {
                                    errorDialogMessage = e.toString()
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF6600)),
                        shape = RoundedCornerShape(8.dp),
                        enabled = !isLoading,
                        modifier = Modifier.testTag("save_coupon_button")
                    ) {
                        Text("Guardar cupón", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    errorDialogMessage?.let { fullError ->
        AlertDialog(
            onDismissRequest = { errorDialogMessage = null },
            title = {
                Text(
                    text = "Error al guardar cupón",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    SelectionContainer {
                        Text(
                            text = fullError,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { errorDialogMessage = null },
                    modifier = Modifier.testTag("error_dialog_close_button")
                ) {
                    Text("Cerrar")
                }
            }
        )
    }
}
