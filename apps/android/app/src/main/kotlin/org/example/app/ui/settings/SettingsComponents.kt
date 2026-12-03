package org.example.app.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import org.example.app.R
import org.example.app.ui.theme.appColors

/** Shapes and spacing shared by every Settings page and the info pages (same card radius). */
internal object SettingsDims {
    val CardRadius = 16.dp
    val Edge = 12.dp
    val Gap = 12.dp
    val RowPadding = 16.dp
    val MinRow = 56.dp
}

/** From this font scale on, a row's trailing value moves under its title instead of beside it. */
private const val STACK_FROM_SCALE = 1.5f

/** The icon tile grows with the text, but no further than 1.3 times. */
@Composable
private fun tileScale(): Float = LocalDensity.current.fontScale.coerceIn(1f, 1.3f)

/** A sub-screen: top bar with Back, then a scrolling list of cards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    val page = appColors().groupedBackground
    Scaffold(
        modifier = modifier,
        containerColor = page,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page),
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = stringResource(R.string.back)) }
                },
            )
        },
    ) { padding -> LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), content = content) }
}

/** The rows of one [SettingsCard]; each is drawn with an inset divider before the next. */
class CardRows {
    internal val rows = mutableListOf<@Composable () -> Unit>()
    fun row(content: @Composable () -> Unit) { rows += content }
}

/**
 * A rounded card that groups rows (the same surface and radius as the info pages), with a divider between rows.
 * [tiled] says the rows lead with a colour tile, so the divider starts under the title instead of under the tile.
 */
@Composable
fun SettingsCard(modifier: Modifier = Modifier, tiled: Boolean = false, content: CardRows.() -> Unit) {
    val rows = CardRows().apply(content).rows
    val inset = SettingsDims.RowPadding + (if (tiled) 32.dp * tileScale() + 12.dp else 0.dp)
    Surface(
        modifier.fillMaxWidth().padding(horizontal = SettingsDims.Edge, vertical = SettingsDims.Gap / 2),
        shape = RoundedCornerShape(SettingsDims.CardRadius),
        color = appColors().groupedCard,
    ) {
        Column {
            rows.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = inset), color = MaterialTheme.colorScheme.outlineVariant)
                row()
            }
        }
    }
}

/** A card of rows added to the list. */
fun LazyListScope.cardItem(key: Any? = null, tiled: Boolean = false, content: CardRows.() -> Unit) {
    item(key = key) { SettingsCard(tiled = tiled, content = content) }
}

/** A white icon on a rounded colour square; 32dp, growing with the text up to 1.3 times. */
@Composable
fun IconTile(@DrawableRes icon: Int, color: Color, modifier: Modifier = Modifier) {
    val scale = tileScale()
    Box(
        modifier.size(32.dp * scale).clip(RoundedCornerShape(8.dp * scale)).background(color),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp * scale)) }
}

/**
 * One row inside a card: a leading tile or icon, the title (wraps), an optional subtitle (wraps), an optional trailing
 * value in bodyMedium, then a chevron or a trailing control. At large text the value moves under the title.
 */
@Composable
fun SettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitle2: String? = null,
    @DrawableRes icon: Int? = null,
    tile: Color? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    titleColor: Color = Color.Unspecified,
    value: String? = null,
    valueDot: Color? = null,
    chevron: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val stacked = value != null && LocalDensity.current.fontScale >= STACK_FROM_SCALE
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = SettingsDims.MinRow).padding(horizontal = SettingsDims.RowPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            leading != null -> leading()
            icon != null && tile != null -> IconTile(icon, tile)
            icon != null -> Icon(painterResource(icon), contentDescription = null, tint = iconTint)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (subtitle2 != null) Text(subtitle2, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (stacked) ValueText(value!!, valueDot, TextAlign.Start)
        }
        if (value != null && !stacked) ValueText(value, valueDot, TextAlign.End, Modifier.widthIn(max = 168.dp))
        trailing?.invoke()
        if (chevron) Icon(painterResource(R.drawable.ic_chevron), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A row's trailing value: bodyMedium, secondary colour, optional status dot in front. */
@Composable
private fun ValueText(value: String, dot: Color?, align: TextAlign, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align, modifier = Modifier.weight(1f, fill = false))
    }
}

/** A navigation row: tile, title, optional value, chevron. */
@Composable
internal fun SettingsRow(@DrawableRes icon: Int, tile: Color, title: String, value: String? = null, valueDot: Color? = null, onClick: () -> Unit) {
    SettingsItem(
        title,
        Modifier.clickable(onClickLabel = title, role = Role.Button, onClick = onClick),
        icon = icon, tile = tile, value = value, valueDot = valueDot, chevron = true,
    )
}

/** A section title above a card, in the accent colour. */
@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(PaddingValues(start = SettingsDims.Edge + SettingsDims.RowPadding, end = 16.dp, top = 18.dp, bottom = 4.dp)).semantics { heading() },
    )
}

/** The explanation under a card (or the error, in the danger colour). */
@Composable
fun FooterText(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = SettingsDims.Edge + SettingsDims.RowPadding, end = SettingsDims.Edge + SettingsDims.RowPadding, top = 4.dp, bottom = 8.dp),
    )
}

/** A radio choice row; selected state is announced by TalkBack. */
@Composable
fun RadioRow(title: String, subtitle: String?, selected: Boolean, onSelect: () -> Unit) {
    SettingsItem(
        title,
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        subtitle = subtitle,
        leading = { RadioButton(selected = selected, onClick = null) },
    )
}

@Composable
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    SettingsItem(
        title,
        Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        subtitle = subtitle,
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    )
}

data class Choice<T>(val value: T, val title: String, val subtitle: String? = null)

/** A row showing the current choice; tapping opens a dialog with the options. */
@Composable
fun <T> ChoiceRow(title: String, choices: List<Choice<T>>, selected: T, onSelect: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val current = choices.firstOrNull { it.value == selected }?.title.orEmpty()
    SettingsItem(
        title,
        Modifier.clickable(onClickLabel = title, role = Role.Button) { open = true },
        value = current,
        chevron = true,
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    for (choice in choices) {
                        RadioRow(choice.title, choice.subtitle, choice.value == selected) { open = false; onSelect(choice.value) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
