package com.mocas.ui.components.events

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.mocas.R

@Composable
fun ProgressSummary(
    modifier: Modifier,
    completedCount: Int,
    totalCount: Int,
    periodName: String? = null
) {
    val progressTitle = if (periodName != null) {
        stringResource(R.string.progreso_periodo_nombre, periodName)
    } else {
        stringResource(R.string.lista_sin_periodo_activo)
    }
    Column(modifier = modifier) {
        Text(
            text = progressTitle,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.actividades_completadas_formato, completedCount, totalCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
