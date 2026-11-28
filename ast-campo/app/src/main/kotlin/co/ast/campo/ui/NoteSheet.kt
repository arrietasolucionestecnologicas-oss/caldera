@file:OptIn(ExperimentalMaterial3Api::class)

package co.ast.campo.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import co.ast.campo.core.NoteText

/**
 * Nota oculta de una foto: se escribe o se dicta. Se guarda al cerrar la hoja (también al deslizarla hacia abajo),
 * para no perder lo dictado con las manos ocupadas. "Borrar nota" la elimina. El dictado usa el reconocimiento de
 * voz del propio teléfono (RecognizerIntent), sin pedir permiso de micrófono a la app.
 */
@Composable
fun NoteSheet(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    // Con nota vacía se abre el teclado; con una nota existente se muestra para leerla, sin teclado.
    LaunchedEffect(Unit) { if (initial.isEmpty()) focus.requestFocus() }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val said = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (said != null) text = NoteText.appendDictation(text, said)
        }
    }

    fun dictate() {
        voiceError = null
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla ahora")
        }
        try {
            voice.launch(intent)
        } catch (_: ActivityNotFoundException) {
            voiceError = "Este teléfono no tiene dictado por voz. Usa el micrófono del teclado."
        }
    }

    fun finish() {
        if (text != initial) onSave(text)
        onDismiss()
    }

    ModalBottomSheet(onDismissRequest = ::finish, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(NoteText.MAX_LENGTH) },
                label = { Text("Nota (solo se ve aquí, no va en la foto)") },
                minLines = 5,
                maxLines = 12,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                supportingText = {
                    Text(voiceError ?: "Se guarda al cerrar. También puedes dictar con el micrófono del teclado.")
                },
                isError = voiceError != null,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                BigButton("Dictar", Icons.Filled.Mic, ::dictate, Modifier.weight(1f), outlined = true)
                BigButton("Guardar", null, ::finish, Modifier.weight(1f))
            }
            if (initial.isNotEmpty() || text.isNotEmpty()) {
                TextButton(
                    onClick = { text = ""; onSave(""); onDismiss() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Borrar nota", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
