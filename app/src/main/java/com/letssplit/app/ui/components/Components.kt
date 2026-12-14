package com.letssplit.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.letssplit.app.logic.Money
import com.letssplit.app.model.MAX_PEOPLE
import com.letssplit.app.model.AppCurrency
import com.letssplit.app.model.PersonDraft
import com.letssplit.app.model.SavedContact
import com.letssplit.app.model.defaultPersonName
import com.letssplit.app.ui.theme.Brand

private val PersonColors = listOf(
    Color(0xFF10B981), Color(0xFF6366F1), Color(0xFFF59E0B), Color(0xFFEF4444),
    Color(0xFF06B6D4), Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF84CC16),
)

fun personColor(index: Int): Color = PersonColors[index.mod(PersonColors.size)]

private fun initials(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.isEmpty() -> "?"
        words.size == 2 && words[1].length == 1 -> words[1].uppercase() // "Person A" -> "A"
        words.size == 1 -> words[0].take(1).uppercase()
        else -> (words[0].take(1) + words[1].take(1)).uppercase()
    }
}

@Composable
fun Avatar(name: String, index: Int, size: Dp = 36.dp) {
    Box(
        modifier = Modifier.size(size).clip(CircleShape).background(personColor(index)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(name),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.38f).sp,
        )
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val color = MaterialTheme.colorScheme.surfaceContainerLowest
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = border) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, border = border) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun PersonChip(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color else Color.Transparent, label = "chipBg")
    val fg by animateColorAsState(
        when {
            !selected -> MaterialTheme.colorScheme.onSurface
            color.luminance() > 0.6f -> Color(0xFF111111)
            else -> Color.White
        },
        label = "chipFg"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = fg)
                Spacer(Modifier.width(4.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
        }
    }
}

/** Step 2 pop-up: number of people + names (typed, saved or from the phone contacts). */
@Composable
fun PeopleDialog(
    initial: List<PersonDraft>,
    saved: List<SavedContact>,
    onDismiss: () -> Unit,
    onConfirm: (List<PersonDraft>) -> Unit,
) {
    val people = remember {
        mutableStateListOf<PersonDraft>().apply {
            addAll(
                if (initial.isEmpty()) listOf(PersonDraft(defaultPersonName(0)), PersonDraft(defaultPersonName(1)))
                else initial
            )
        }
    }
    var pickFor by remember { mutableStateOf<Int?>(null) }
    val openPhoneBook = rememberPhoneContactPicker { name, phone ->
        pickFor?.let { i -> if (i in people.indices) people[i] = PersonDraft(name.take(24), phone) }
        pickFor = null
    }

    pickFor?.let { index ->
        AlertDialog(
            onDismissRequest = { pickFor = null },
            title = { Text("Choose a person") },
            text = {
                Column {
                    if (saved.isEmpty()) {
                        Text(
                            "No saved people yet. People you type in are saved automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LazyColumn(Modifier.heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(saved, key = { it.id }) { c ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                    .clickable {
                                        people[index] = PersonDraft(c.name.take(24), c.phone)
                                        pickFor = null
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                if (c.phone.isNotBlank()) {
                                    Text(
                                        c.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { openPhoneBook() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Contacts, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pick from phone contacts")
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pickFor = null }) { Text("Cancel") } },
        )
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).imePadding(),
        ) {
            Column(Modifier.padding(24.dp)) {
                Text("Who's splitting?", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Type names, or pick saved people and phone contacts with the contacts button.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("People", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilledTonalIconButton(
                        onClick = { people.removeAt(people.lastIndex) },
                        enabled = people.size > 2,
                    ) { Icon(Icons.Rounded.Remove, "Fewer people") }
                    Text(
                        "${people.size}",
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(44.dp),
                    )
                    FilledTonalIconButton(
                        onClick = { people.add(PersonDraft(defaultPersonName(people.size))) },
                        enabled = people.size < MAX_PEOPLE,
                    ) { Icon(Icons.Rounded.Add, "More people") }
                }
                Spacer(Modifier.height(16.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(people) { i, p ->
                        Column(
                            Modifier.fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                "Person ${i + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(p.name.ifBlank { defaultPersonName(i) }, i)
                                Spacer(Modifier.width(12.dp))
                                OutlinedTextField(
                                    value = p.name,
                                    onValueChange = { people[i] = p.copy(name = it.take(24)) },
                                    singleLine = true,
                                    placeholder = { Text(defaultPersonName(i)) },
                                    shape = RoundedCornerShape(14.dp),
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { pickFor = i }) {
                                    Icon(Icons.Outlined.Contacts, "Choose from contacts")
                                }
                            }
                            OutlinedTextField(
                                value = p.phone,
                                onValueChange = { people[i] = p.copy(phone = it.filter { ch -> ch.isDigit() || ch in "+- ()" }.take(20)) },
                                singleLine = true,
                                label = { Text("Phone (optional)") },
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                PrimaryButton("Continue", onClick = { onConfirm(people.toList()) })
            }
        }
    }
}

/** Add/edit an item or a charge. */
@Composable
fun EntryDialog(
    title: String,
    initialName: String,
    initialAmount: Double?,
    allowDiscount: Boolean,
    currency: AppCurrency,
    onDismiss: () -> Unit,
    onSave: (name: String, amount: Double, qty: Int) -> Unit,
    showQty: Boolean = false,
    initialQty: Int = 1,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(initialName) }
    var amountText by remember { mutableStateOf(initialAmount?.let { Money.plain(it) } ?: "") }
    var isDiscount by remember { mutableStateOf((initialAmount ?: 0.0) < 0) }
    var qtyText by remember { mutableStateOf(initialQty.toString()) }
    val parsed = Money.parse(amountText, currency)?.let { kotlin.math.abs(it) }
    val qty = if (showQty) qtyText.toIntOrNull() else 1
    val valid = name.isNotBlank() && parsed != null && parsed > 0 && qty != null && qty in 1..999

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showQty) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Quantity") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text(if (showQty) "Price each" else "Amount") },
                    prefix = { Text("${currency.symbol} ") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showQty && parsed != null && qty != null && qty > 1) {
                    Text(
                        "Total: ${Money.format(parsed * qty, currency.decimals > 0 || parsed != kotlin.math.floor(parsed), currency)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (allowDiscount) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("This is a discount", modifier = Modifier.weight(1f))
                        Switch(
                            checked = isDiscount,
                            onCheckedChange = { isDiscount = it },
                            colors = SwitchDefaults.colors(checkedTrackColor = Brand),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    val v = parsed ?: return@TextButton
                    onSave(name.trim(), if (allowDiscount && isDiscount) -v else v, qty ?: 1)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Delete") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
