package it.clubaudiolibro.gymlog.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.clubaudiolibro.gymlog.ui.theme.*
import java.util.Locale

fun String.caps(): String = uppercase(Locale.ITALIAN)

@Composable
fun TkIcon(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 24.dp, description: String? = null) {
    Icon(icon, contentDescription = description, modifier = modifier.size(size), tint = tint)
}

enum class BtnKind { Primary, Secondary, Danger }

/** Pulsante squadrato (angoli 8 dp), alto almeno 48 dp. */
@Composable
fun TkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: BtnKind = BtnKind.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val bg = if (!enabled) Pista.Line else if (kind == BtnKind.Primary) Pista.Lime else Color.Transparent
    val fg = when {
        !enabled -> Pista.TextDim
        kind == BtnKind.Primary -> Pista.OnLime
        kind == BtnKind.Danger -> Pista.Danger
        else -> Pista.Text
    }
    val border = when {
        !enabled || kind == BtnKind.Primary -> null
        kind == BtnKind.Danger -> BorderStroke(1.dp, Pista.Danger.copy(alpha = 0.6f))
        else -> BorderStroke(1.dp, Pista.LineStrong)
    }
    Row(
        modifier
            .heightIn(min = if (compact) 44.dp else 52.dp)
            .clip(TkShape)
            .background(bg)
            .then(if (border != null) Modifier.border(border, TkShape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            TkIcon(icon, tint = fg, size = 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text.caps(), style = Tk.button, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Pulsante a icona con area da toccare di 48 dp. */
@Composable
fun TkIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Pista.Text,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(48.dp)
            .clip(TkShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { TkIcon(icon, tint = if (enabled) tint else Pista.TextDim) }
}

@Composable
fun TkCard(modifier: Modifier = Modifier, color: Color = Pista.Surface, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(TkShape).background(color), content = content)
}

/** Etichetta di sezione: condensed maiuscolo, grigia. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.caps(), style = Tk.label, color = Pista.TextDim, modifier = modifier.padding(top = 20.dp, bottom = 8.dp))
}

@Composable
fun TkChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(TkShape)
            .background(if (selected) Pista.Lime else Pista.Surface)
            .border(1.dp, if (selected) Pista.Lime else Pista.Line, TkShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            TkIcon(icon, tint = if (selected) Pista.OnLime else Pista.TextDim, size = 18.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = Tk.bodyMedium.copy(fontSize = 15.sp), color = if (selected) Pista.OnLime else Pista.Text, maxLines = 1)
    }
}

@Composable
fun TkField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    error: Boolean = false,
    textAlign: TextAlign = TextAlign.Start,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label != null) Text(label.caps(), style = Tk.label, color = Pista.TextDim, modifier = Modifier.padding(bottom = 6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = Tk.body.copy(color = Pista.Text, textAlign = textAlign),
            cursorBrush = SolidColor(Pista.Lime),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(TkShape)
                        .background(Pista.Surface)
                        .border(1.dp, if (error) Pista.Danger else if (focused) Pista.Lime else Pista.LineStrong, TkShape)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = Tk.body, color = Pista.TextDim)
                    inner()
                }
            },
        )
    }
}

/** Riquadro di avviso (ambra) o informativo; se ha un'azione, si tocca tutto. */
@Composable
fun TkBanner(
    icon: ImageVector,
    label: String,
    title: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    amber: Boolean = true,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val bg = if (amber) Pista.AmberBg else Pista.Surface
    val accent = if (amber) Pista.Amber else Pista.Lime
    Row(
        modifier
            .fillMaxWidth()
            .clip(TkShape)
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.5f), TkShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TkIcon(icon, tint = accent)
        Column(Modifier.weight(1f)) {
            Text(label.caps(), style = Tk.label, color = accent)
            Text(title, style = Tk.bodyMedium, color = Pista.Text)
            if (sub != null) Text(sub, style = Tk.caption, color = Pista.TextDim)
        }
        if (actionLabel != null) Text(actionLabel.caps(), style = Tk.label, color = accent)
    }
}

/** Riga di un elenco: titolo, sottotitolo, elemento iniziale e finale. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    titleStyle: androidx.compose.ui.text.TextStyle = Tk.bodyMedium,
    titleColor: Color = Pista.Text,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(TkShape)
            .background(Pista.Surface)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = titleStyle, color = titleColor)
            if (subtitle != null) Text(subtitle, style = Tk.caption, color = Pista.TextDim)
        }
        trailing?.invoke()
    }
}

@Composable
fun Chevron() = TkIcon(TkIcons.ChevronRight, tint = Pista.TextDim, size = 20.dp)

/** Spunta quadrata: lime quando fatta. */
@Composable
fun SquareCheck(checked: Boolean, onToggle: () -> Unit, description: String, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    Box(
        modifier
            .size(48.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics {
                contentDescription = description
                stateDescription = if (checked) "Fatto" else "Da fare"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(TkShapeSmall)
                .background(if (checked) (if (dimmed) Pista.LimeDim else Pista.Lime) else Color.Transparent)
                .border(2.dp, if (checked) (if (dimmed) Pista.LimeDim else Pista.Lime) else Pista.LineStrong, TkShapeSmall),
            contentAlignment = Alignment.Center,
        ) { if (checked) TkIcon(TkIcons.Check, tint = Pista.OnLime, size = 22.dp) }
    }
}

/** Stelline da 1 a 5 (solo lettura). */
@Composable
fun StarsRow(value: Int?, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Row(
        modifier.semantics { contentDescription = if (value == null) "Nessuna stellina" else "$value stelle su 5" },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (i in 1..5) TkIcon(TkIcons.Star, tint = if (value != null && i <= value) Pista.Lime else Pista.LineStrong, size = size)
    }
}

/** Stelline da toccare. */
@Composable
fun StarsInput(value: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (i in 1..5) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(TkShape)
                    .clickable(role = Role.Button) { onSelect(i) }
                    .semantics { contentDescription = if (i == 1) "1 stella" else "$i stelle" },
                contentAlignment = Alignment.Center,
            ) { TkIcon(TkIcons.Star, tint = if (value != null && i <= value) Pista.Lime else Pista.LineStrong, size = 40.dp) }
        }
    }
}

@Composable
fun EfficacyBadge(efficacy: String?, modifier: Modifier = Modifier) {
    val (label, fg, bd) = when (efficacy) {
        "alta" -> Triple("Alta", Pista.Lime, Pista.Lime)
        "media" -> Triple("Media", Pista.Text, Pista.LineStrong)
        "bassa" -> Triple("Bassa", Pista.TextDim, Pista.Line)
        else -> return
    }
    Text(
        label.caps(), style = Tk.label.copy(fontSize = 12.sp), color = fg,
        modifier = modifier
            .border(1.dp, bd, TkShapeSmall)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .semantics { contentDescription = "Efficacia $label" },
    )
}

/** Cerchietto-quadratino colorato del tipo di voce (lime = allenamento, ciano = attività). */
@Composable
fun KindDot(activity: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.size(12.dp).clip(RoundedCornerShapeSmall).background(if (activity) Pista.Cyan else Pista.Lime))
}

private val RoundedCornerShapeSmall = androidx.compose.foundation.shape.RoundedCornerShape(3.dp)

@Composable
fun EmptyState(title: String, text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, action: (@Composable () -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) TkIcon(icon, tint = Pista.TextDim, size = 36.dp)
        Text(title.caps(), style = Tk.heading, color = Pista.Text, textAlign = TextAlign.Center)
        Text(text, style = Tk.body, color = Pista.TextDim, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

/** Intestazione di una schermata: titolo grande, eventuale freccia indietro, azioni e pulsante del timer. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    showTimer: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(start = if (onBack != null) 8.dp else ScreenMargin, end = ScreenMargin, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) TkIconButton(TkIcons.ChevronLeft, "Indietro", onBack)
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                title.caps(), style = if (onBack != null) Tk.heading.copy(fontSize = 30.sp, lineHeight = 32.sp) else Tk.title,
                color = Pista.Text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) Text(subtitle, style = Tk.caption, color = Pista.TextDim)
        }
        actions()
        if (showTimer) TimerButton()
    }
}
