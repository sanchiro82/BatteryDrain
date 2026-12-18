package pl.foxsoftware.batterywatch.ui

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import pl.foxsoftware.batterywatch.R

/**
 * Selector de idioma por aplicación con el API de Android 13. La elección la guarda el sistema y
 * aparece también en Ajustes → Aplicaciones → Battery → Idioma, porque el manifiesto declara localeConfig.
 * En Android 12 no existe ese API: la app sigue el idioma del sistema.
 */
@Composable
fun LanguageChips(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val ctx = LocalContext.current
    val manager = remember { ctx.getSystemService(LocaleManager::class.java) }
    var current by remember { mutableStateOf(manager?.applicationLocales?.toLanguageTags().orEmpty()) }

    fun apply(tag: String) {
        current = tag
        manager?.applicationLocales =
            if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
    }

    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            "" to stringResource(R.string.lang_system),
            "en" to stringResource(R.string.lang_en),
            "es" to stringResource(R.string.lang_es),
        ).forEach { (tag, label) ->
            FilterChip(selected = current == tag, onClick = { apply(tag) }, label = { Text(label) })
        }
    }
}
