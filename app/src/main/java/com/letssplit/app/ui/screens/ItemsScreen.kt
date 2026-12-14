package com.letssplit.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.letssplit.app.logic.Money
import com.letssplit.app.model.AppCurrency
import com.letssplit.app.model.BillItem
import com.letssplit.app.model.Charge
import com.letssplit.app.model.Person
import com.letssplit.app.model.PersonDraft
import com.letssplit.app.ui.SplitViewModel
import com.letssplit.app.ui.components.EntryDialog
import com.letssplit.app.ui.components.PeopleDialog
import com.letssplit.app.ui.components.PersonChip
import com.letssplit.app.ui.components.SecondaryButton
import com.letssplit.app.ui.components.SoftCard
import com.letssplit.app.ui.components.personColor
import com.letssplit.app.ui.theme.Warning
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemsScreen(vm: SplitViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val bill = state.bill
    val dec = bill.usesDecimals
    val cur = bill.currency

    // null = closed; id == -1 means "new"
    var itemDialog by remember { mutableStateOf<BillItem?>(null) }
    var chargeDialog by remember { mutableStateOf<Charge?>(null) }

    val unassigned = bill.items.count { it.assignees.isEmpty() }
    val itemsTotal = bill.items.sumOf { it.price }
    val chargesTotal = bill.charges.sumOf { it.amount }
    val canContinue = bill.items.isNotEmpty() && unassigned == 0 && bill.people.isNotEmpty()

    androidx.compose.material3.Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Who had what?") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = vm::openPeopleDialog) { Icon(Icons.Outlined.Group, "Edit people") }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 12.dp) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Total",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                Money.format(itemsTotal + chargesTotal, dec, cur),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Button(
                            onClick = onDone,
                            enabled = canContinue,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.height(52.dp),
                        ) {
                            Text("OK", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Check, null, Modifier.size(18.dp))
                        }
                    }
                    if (unassigned > 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "$unassigned ${if (unassigned == 1) "item needs" else "items need"} someone",
                            style = MaterialTheme.typography.labelMedium,
                            color = Warning,
                        )
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.notice?.let { msg ->
                item(key = "notice") { NoticeCard(msg, onClose = vm::dismissNotice) }
            }

            items(bill.items, key = { it.id }) { item ->
                ItemCard(
                    item = item,
                    people = bill.people,
                    decimals = dec,
                    currency = cur,
                    onToggle = { pid -> vm.toggleAssignee(item.id, pid) },
                    onEveryone = { vm.toggleEveryone(item.id) },
                onUnits = { pid, u -> vm.setUnits(item.id, pid, u) },
                    onEdit = { itemDialog = item },
                )
            }

            item(key = "addItem") {
                SecondaryButton(
                    "Add item",
                    onClick = { itemDialog = BillItem(-1, "", 0.0) },
                    icon = Icons.Rounded.Add,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "chargesHeader") {
                Column(Modifier.padding(top = 12.dp, start = 4.dp)) {
                    Text("Tax, service & discounts", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Shared based on what each person ordered",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(bill.charges, key = { "charge${it.id}" }) { charge ->
                SoftCard(onClick = { chargeDialog = charge }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(charge.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text(
                            Money.format(charge.amount, dec, cur),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (charge.amount < 0) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            item(key = "addCharge") {
                TextButton(onClick = { chargeDialog = Charge(-1, "", 0.0) }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add tax, service or discount")
                }
            }

            bill.receiptTotal?.let { receipt ->
                item(key = "check") {
                    val current = itemsTotal + chargesTotal
                    val matches = abs(receipt - current) < 1.0
                    Text(
                        if (matches) "✓ Matches the receipt total (${Money.format(receipt, dec, cur)})"
                        else "Receipt total is ${Money.format(receipt, dec, cur)}, " +
                            "you have ${Money.format(current, dec, cur)}. " +
                            "Check for missing or misread items.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (matches) MaterialTheme.colorScheme.secondary else Warning,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }

    itemDialog?.let { editing ->
        val isNew = editing.id == -1L
        EntryDialog(
            title = if (isNew) "Add item" else "Edit item",
            initialName = editing.name,
            initialAmount = if (isNew) null else editing.unitPrice,
            showQty = true,
            initialQty = editing.qty,
            allowDiscount = false,
            currency = cur,
            onDismiss = { itemDialog = null },
            onSave = { name, amount, qty ->
                vm.saveItem(if (isNew) null else editing.id, name, amount, qty)
                itemDialog = null
            },
            onDelete = if (isNew) null else ({ vm.deleteItem(editing.id); itemDialog = null }),
        )
    }

    chargeDialog?.let { editing ->
        val isNew = editing.id == -1L
        EntryDialog(
            title = if (isNew) "Add charge" else "Edit charge",
            initialName = editing.name,
            initialAmount = if (isNew) null else editing.amount,
            allowDiscount = true,
            currency = cur,
            onDismiss = { chargeDialog = null },
            onSave = { name, amount, _ ->
                vm.saveCharge(if (isNew) null else editing.id, name, amount)
                chargeDialog = null
            },
            onDelete = if (isNew) null else ({ vm.deleteCharge(editing.id); chargeDialog = null }),
        )
    }

    if (state.showPeopleDialog) {
        PeopleDialog(
            initial = bill.people.map { PersonDraft(it.name, it.phone) },
            saved = profile.contacts,
            onDismiss = vm::closePeopleDialog,
            onConfirm = vm::setPeople,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemCard(
    item: BillItem,
    people: List<Person>,
    decimals: Boolean,
    currency: AppCurrency,
    onToggle: (Int) -> Unit,
    onEveryone: () -> Unit,
    onUnits: (Int, Int) -> Unit,
    onEdit: () -> Unit,
) {
    SoftCard {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(vertical = 2.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text("${item.qty}x ${item.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(
                Money.format(item.price, decimals, currency),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (item.qty > 1) {
            Text(
                "${Money.format(item.unitPrice, decimals, currency)} each",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val n = item.assignees.size
        if (n > 1 && !item.hasCustomUnits) {
            Text(
                "Split $n ways · ${Money.format(item.price / n, decimals, currency)} each",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            people.forEachIndexed { index, person ->
                PersonChip(
                    label = person.name,
                    selected = person.id in item.assignees,
                    color = personColor(index),
                    onClick = { onToggle(person.id) },
                )
            }
            if (people.size > 2) {
                PersonChip(
                    label = "Everyone",
                    selected = n == people.size,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = onEveryone,
                )
            }
        }
        if (item.qty > 1 && n > 0) {
            Spacer(Modifier.height(8.dp))
            val assigned = item.assignees.sumOf { item.weightOf(it) }
            Text(
                if (item.units.isEmpty()) "Shared equally. Use + / - to set how many each person had."
                else "$assigned of ${item.qty} units assigned",
                style = MaterialTheme.typography.labelMedium,
                color = if (item.units.isNotEmpty() && assigned != item.qty) Warning else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            people.filter { it.id in item.assignees }.forEach { person ->
                val w = item.weightOf(person.id)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(person.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onUnits(person.id, w - 1) }, enabled = w > 1) {
                        Icon(Icons.Rounded.Remove, "Fewer")
                    }
                    Text("$w", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { onUnits(person.id, w + 1) }) {
                        Icon(Icons.Rounded.Add, "More")
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeCard(message: String, onClose: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Info, null, Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Dismiss", Modifier.size(18.dp)) }
        }
    }
}
