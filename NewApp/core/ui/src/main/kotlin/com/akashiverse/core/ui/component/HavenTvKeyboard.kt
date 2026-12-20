package com.akashiverse.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.akashiverse.core.designsystem.theme.HavenColors
import com.akashiverse.core.designsystem.theme.HavenGlassStyle
import com.akashiverse.core.designsystem.theme.HavenGlassTokens

private val TV_KEYBOARD_ROWS: List<List<String>> = listOf(
    listOf("A", "B", "C", "D", "E", "F"),
    listOf("G", "H", "I", "J", "K", "L"),
    listOf("M", "N", "O", "P", "Q", "R"),
    listOf("S", "T", "U", "V", "W", "X"),
    listOf("Y", "Z", "0", "1", "2", "3"),
    listOf("4", "5", "6", "7", "8", "9"),
)

/**
 * Teclado compacto integrado estilo Netflix para Android TV (cuadrícula 6×6 + acciones rápidas).
 *
 * Nunca invoca el IME del sistema (Gboard TV), evitando bloqueos de foco, picos de RAM y ANR
 * en televisores con hardware modesto como Xiaomi MiTV-MOOR6.
 */
@Composable
fun HavenTvKeyboard(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Escribe para buscar...",
    maxLength: Int = 48,
    requestInitialFocus: Boolean = false,
    onSubmit: (() -> Unit)? = null,
) {
    val firstKeyFocus = remember { FocusRequester() }
    val keyShape = RoundedCornerShape(8.dp)

    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) {
            runCatching { firstKeyFocus.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .havenGlass(
                shape = HavenGlassTokens.PanelShape,
                tint = HavenColors.SurfaceBase,
                style = HavenGlassStyle.Panel,
            )
            .focusGroup()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Campo de texto visual de solo lectura (nunca abre teclado del sistema)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(HavenColors.BgPrimary.copy(alpha = 0.85f))
                .border(1.dp, HavenColors.Border.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = if (value.isEmpty()) placeholder else "$value|",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (value.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                ),
                color = if (value.isEmpty()) HavenColors.TextSecondary else HavenColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Fila superior de acciones rápidas (Espacio, Ñ, Borrar, Limpiar)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            TvKeyCell(
                label = "Espacio",
                contentDescription = "Espacio",
                shape = keyShape,
                onClick = {
                    if (value.isNotEmpty() && !value.endsWith(' ') && value.length < maxLength) {
                        onValueChange("$value ")
                    }
                },
                modifier = Modifier.weight(1.45f),
            )
            TvKeyCell(
                label = "Ñ",
                contentDescription = "Letra Ñ",
                shape = keyShape,
                onClick = {
                    if (value.length < maxLength) onValueChange("${value}ñ")
                },
                modifier = Modifier.weight(0.65f),
            )
            TvKeyCell(
                label = "⌫",
                contentDescription = "Borrar última letra",
                shape = keyShape,
                onClick = {
                    if (value.isNotEmpty()) onValueChange(value.dropLast(1))
                },
                modifier = Modifier.weight(0.95f),
            )
            TvKeyCell(
                label = "Limpiar",
                contentDescription = "Limpiar texto",
                shape = keyShape,
                accent = value.isNotEmpty(),
                onClick = {
                    if (value.isNotEmpty()) onValueChange("")
                },
                modifier = Modifier.weight(1.15f),
            )
        }

        // Cuadrícula compacta 6×6 alineada exactamente para D-Pad (A-Z, 0-9)
        TV_KEYBOARD_ROWS.forEachIndexed { rowIndex, rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                rowKeys.forEachIndexed { colIndex, letter ->
                    val isFirst = rowIndex == 0 && colIndex == 0
                    TvKeyCell(
                        label = letter,
                        contentDescription = letter,
                        shape = keyShape,
                        onClick = {
                            if (value.length < maxLength) {
                                onValueChange(value + letter.lowercase())
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .then(if (isFirst) Modifier.focusRequester(firstKeyFocus) else Modifier),
                    )
                }
            }
        }

        if (onSubmit != null) {
            TvKeyCell(
                label = "Buscar ahora",
                contentDescription = "Confirmar búsqueda",
                shape = keyShape,
                accent = true,
                onClick = onSubmit,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TvKeyCell(
    label: String,
    contentDescription: String,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        focused -> HavenColors.AccentPrimary
        accent -> HavenColors.SurfaceHigh
        else -> HavenColors.SurfaceAlt.copy(alpha = 0.85f)
    }
    val fg = when {
        focused -> HavenColors.BgPrimary
        accent -> HavenColors.AccentBright
        else -> HavenColors.TextPrimary
    }
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(shape)
            .background(bg, shape)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) HavenColors.AccentBright else HavenColors.Border.copy(alpha = 0.45f),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .semantics {
                this.role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (focused || accent) FontWeight.Bold else FontWeight.Medium,
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
