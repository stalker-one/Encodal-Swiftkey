package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.prefs.KeyboardPreferences
import com.example.keyboard.model.KeyboardLanguage
import com.example.keyboard.model.LanguageCatalog
import com.example.ui.SwiftKeyViewModel

@Composable
fun LanguagesScreen(
    viewModel: SwiftKeyViewModel,
    onShowSnackbar: (String) -> Unit
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    val allLanguages = remember { LanguageCatalog.allLanguages }
    val filteredLanguages = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) allLanguages
        else allLanguages.filter {
            it.displayName.lowercase().contains(q) ||
                it.nativeName.lowercase().contains(q) ||
                it.region.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .widthIn(max = 760.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Multilingual Keyboard", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Supports ${allLanguages.size}+ languages • Enable up to ${KeyboardPreferences.MAX_ACTIVE_LANGUAGES} at once",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    "${prefs.activeLanguageCodes.size}/${KeyboardPreferences.MAX_ACTIVE_LANGUAGES} Active",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Active Languages quick switcher
        ElevatedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Active Languages (tap to make primary)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                prefs.activeLanguageCodes.forEach { code ->
                    val lang = LanguageCatalog.getByCode(code)
                    val isPrimary = prefs.currentLanguageCode == code
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setCurrentLanguage(code) }
                            .padding(vertical = 6.dp)
                    ) {
                        Icon(
                            if (isPrimary) Icons.Default.CheckCircle else Icons.Default.Language,
                            contentDescription = null,
                            tint = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(lang.displayName, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("${lang.nativeName} • ${lang.script.label}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isPrimary) {
                            AssistChip(onClick = {}, label = { Text("Active Layout", fontSize = 11.sp) })
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search ${allLanguages.size}+ languages (e.g., Spanish, Arabic, Urdu, Turkish)...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("languages_search_input")
        )

        Spacer(Modifier.height(8.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(
                items = filteredLanguages,
                key = { it.code },
                contentType = { "language_row" }
            ) { lang ->
                val enabled = lang.code in prefs.activeLanguageCodes
                val onToggle = remember(lang.code, viewModel) {
                    {
                        viewModel.toggleLanguage(lang.code) {
                            onShowSnackbar("Maximum ${KeyboardPreferences.MAX_ACTIVE_LANGUAGES} active languages reached. Disable one first.")
                        }
                    }
                }
                LanguageRowCard(
                    lang = lang,
                    enabled = enabled,
                    onToggle = onToggle
                )
            }
        }
    }
}

@Composable
private fun LanguageRowCard(
    lang: KeyboardLanguage,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    ElevatedCard(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    lang.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${lang.nativeName} • ${lang.region} • ${lang.script.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = enabled, onCheckedChange = { onToggle() })
        }
    }
}
