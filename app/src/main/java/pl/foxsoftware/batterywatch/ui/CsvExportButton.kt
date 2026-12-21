package pl.foxsoftware.batterywatch.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import pl.foxsoftware.batterywatch.R

/**
 * Botón que pregunta al sistema dónde guardar y escribe el CSV que devuelve [build].
 * El texto se genera al elegir el fichero, no antes, para no trabajar de más si el usuario cancela.
 */
@Composable
fun CsvExportButton(
    label: String,
    suggestedName: () -> String,
    modifier: Modifier = Modifier,
    mime: String = "text/csv",
    savedText: Int = R.string.csv_saved,
    failedText: Int = R.string.csv_failed,
    build: () -> String,
) {
    val ctx = LocalContext.current
    val currentBuild by rememberUpdatedState(build)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            val text = currentBuild()
            ctx.contentResolver.openOutputStream(uri)?.use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
                ?: error("no output stream for $uri")
        }.isSuccess
        Toast.makeText(ctx, if (ok) savedText else failedText, Toast.LENGTH_SHORT).show()
    }
    TextButton(onClick = { launcher.launch(suggestedName()) }, modifier = modifier) {
        Text(label)
    }
}
