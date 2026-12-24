package com.rrpro.eq.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.rrpro.eq.ui.theme.RackPalette

/**
 * Kartu modul bergaya rack unit: header dengan LED status, tombol bypass,
 * dan kontrol urutan (naik/turun) di sisi kanan.
 */
@Composable
fun ModuleRackCard(
    title: String,
    subtitle: String,
    bypassed: Boolean,
    accent: Color,
    onToggleBypass: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RackPalette.Panel,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RackPalette.Line, RoundedCornerShape(14.dp))
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusLed(on = !bypassed, colorOn = accent)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = RackPalette.TextPrimary)
                Spacer(Modifier.width(8.dp))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RackPalette.TextDim)
                Spacer(Modifier.weight(1f))
                if (onMoveUp != null) IconButton(onClick = onMoveUp, modifier = Modifier.padding(0).width(32.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Naik dalam chain", tint = RackPalette.TextDim)
                }
                if (onMoveDown != null) IconButton(onClick = onMoveDown, modifier = Modifier.padding(0).width(32.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Turun dalam chain", tint = RackPalette.TextDim)
                }
                TextButton(onClick = onToggleBypass) {
                    Text(
                        if (bypassed) "BYPASS" else "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bypassed) RackPalette.MeterRed else RackPalette.MeterGreen
                    )
                }
            }
            HorizontalDivider(color = RackPalette.Line, thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
            content()
        }
    }
}
