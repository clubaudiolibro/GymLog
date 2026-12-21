package it.clubaudiolibro.gymlog.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import it.clubaudiolibro.gymlog.ui.theme.*

/** Pulsante del timer di riposo (lime, in alto a destra di ogni schermata). */
@Composable
fun TimerButton(modifier: Modifier = Modifier) {
    Row(
        modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(TkShape).background(Pista.Lime)
            .clickable(role = Role.Button) { }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { TkIcon(TkIcons.Timer, tint = Pista.OnLime, description = "Timer di riposo") }
}
