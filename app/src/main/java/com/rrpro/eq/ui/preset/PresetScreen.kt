package com.rrpro.eq.ui.preset

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rrpro.eq.ui.RackUiState
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.theme.RackPalette

@Composable
fun PresetScreen(state: RackUiState, vm: RackViewModel) {
    var showSave by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { vm.exportPresets(it) } }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.importPresets(it) } }

    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { showSave = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Bookmark, null); Spacer(Modifier.width(6.dp)); Text("Simpan")
            }
            OutlinedButton(onClick = { exportLauncher.launch("rrproeq-presets.json") }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Upload, null); Spacer(Modifier.width(6.dp)); Text("Ekspor")
            }
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "application/octet-stream")) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Download, null); Spacer(Modifier.width(6.dp)); Text("Impor")
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.presets, key = { it.id }) { summary ->
                Card(colors = CardDefaults.cardColors(containerColor = RackPalette.Panel)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(summary.name, style = MaterialTheme.typography.titleMedium, color = RackPalette.TextPrimary)
                            Text(
                                if (summary.builtin) "Bawaan" else "Kustom · ${summary.character ?: "local"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RackPalette.TextDim
                            )
                        }
                        Button(onClick = { vm.loadPreset(summary.id) }) { Text("Muat") }
                        if (!summary.builtin) {
                            IconButton(onClick = { vm.deleteCustomPreset(summary.id) }) {
                                Icon(Icons.Default.Delete, "Hapus", tint = RackPalette.MeterRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSave) {
        AlertDialog(
            onDismissRequest = { showSave = false },
            confirmButton = {
                Button(onClick = {
                    vm.saveCurrentAs(name.trim().ifEmpty { "Preset ${state.presets.size + 1}" })
                    showSave = false; name = ""
                }) { Text("Simpan") }
            },
            dismissButton = { OutlinedButton(onClick = { showSave = false }) { Text("Batal") } },
            title = { Text("Simpan rantai saat ini") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama preset") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }
}
