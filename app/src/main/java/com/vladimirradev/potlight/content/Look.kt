package com.vladimirradev.potlight.content

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Text

/** Dark, warm cards with cream letters: high contrast, and no glare over a bright kitchen. */
val INK = Color(0xE61C130D)
val CREAM = Color(0xFFFFEBD3)
val FLAME = Color(0xFFFFB454)
private val EMBER = Color(0xFF4A3426)

/** The one button of the app: big enough for messy hands and for eyes that miss small text. [spoken] is its accessible name. */
@Composable
fun BigButton(text: String, spoken: String = text, main: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) =
    Button(
        onClick = onClick,
        modifier = Modifier.height(80.dp).semantics { contentDescription = spoken },
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = if (main) FLAME else EMBER, contentColor = if (main) Color(0xFF1C130D) else CREAM),
    ) {
        // Its own text would be read out a second time after [spoken].
        Text(text, Modifier.clearAndSetSemantics { }, fontSize = 30.sp, fontWeight = FontWeight.Medium)
    }
