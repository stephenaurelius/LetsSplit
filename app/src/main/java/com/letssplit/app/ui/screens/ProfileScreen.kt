package com.letssplit.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.letssplit.app.model.BankAccount
import com.letssplit.app.model.SavedContact
import com.letssplit.app.ui.SplitViewModel
import com.letssplit.app.ui.components.SoftCard
import com.letssplit.app.ui.components.rememberPhoneContactPicker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(vm: SplitViewModel, onBack: () -> Unit) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    var editAccount by remember { mutableStateOf<BankAccount?>(null) }
    var editContact by remember { mutableStateOf<SavedContact?>(null) }
    val importContact = rememberPhoneContactPicker { name, phone ->
        vm.saveContact(SavedContact(name = name.trim(), phone = phone))
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Profile") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Bank accounts", style = MaterialTheme.typography.titleLarge)
            Text(
                "Shown under the summary when you share it, as the place to transfer to.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            profile.accounts.forEach { a ->
                SoftCard(onClick = { editAccount = a }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.bank, style = MaterialTheme.typography.titleMedium)
                            Text(a.number, style = MaterialTheme.typography.bodyLarge)
                            if (a.holder.isNotBlank()) {
                                Text(
                                    a.holder,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Include", style = MaterialTheme.typography.labelSmall)
                            Switch(
                                checked = a.includeInShare,
                                onCheckedChange = { vm.saveAccount(a.copy(includeInShare = it)) },
                            )
                        }
                    }
                }
            }
            OutlinedButton(onClick = { editAccount = BankAccount(holder = "", bank = "", number = "") }) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Add bank account")
            }

            Spacer(Modifier.height(12.dp))
            Text("Saved people", style = MaterialTheme.typography.titleLarge)
            Text(
                "Names you use are saved automatically and can be picked next time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            profile.contacts.forEach { c ->
                SoftCard(onClick = { editContact = c }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium)
                            if (c.phone.isNotBlank()) {
                                Text(
                                    c.phone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        IconButton(onClick = { vm.deleteContact(c.id) }) {
                            Icon(Icons.Outlined.Delete, "Delete")
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editContact = SavedContact(name = "") }) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add person")
                }
                OutlinedButton(onClick = { importContact() }) {
                    Icon(Icons.Outlined.Contacts, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("From contacts")
                }
            }
        }
    }

    editAccount?.let { a ->
        val isNew = profile.accounts.none { it.id == a.id }
        var holder by remember(a.id) { mutableStateOf(a.holder) }
        var bank by remember(a.id) { mutableStateOf(a.bank) }
        var number by remember(a.id) { mutableStateOf(a.number) }
        AlertDialog(
            onDismissRequest = { editAccount = null },
            title = { Text(if (isNew) "Add bank account" else "Edit bank account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        bank, { bank = it.take(40) }, label = { Text("Bank name") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    )
                    OutlinedTextField(
                        number, { number = it.filter { c -> c.isLetterOrDigit() || c in "- " }.take(30) },
                        label = { Text("Account number") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    )
                    OutlinedTextField(
                        holder, { holder = it.take(40) }, label = { Text("Account name") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = bank.isNotBlank() && number.isNotBlank(),
                    onClick = {
                        vm.saveAccount(a.copy(holder = holder.trim(), bank = bank.trim(), number = number.trim()))
                        editAccount = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (!isNew) {
                        TextButton(onClick = { vm.deleteAccount(a.id); editAccount = null }) { Text("Delete") }
                    }
                    TextButton(onClick = { editAccount = null }) { Text("Cancel") }
                }
            },
        )
    }

    editContact?.let { c ->
        var name by remember(c.id) { mutableStateOf(c.name) }
        var phone by remember(c.id) { mutableStateOf(c.phone) }
        AlertDialog(
            onDismissRequest = { editContact = null },
            title = { Text(if (c.name.isBlank()) "Add person" else "Edit person") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        name, { name = it.take(24) }, label = { Text("Name") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    )
                    OutlinedTextField(
                        phone, { phone = it.filter { ch -> ch.isDigit() || ch in "+- ()" }.take(20) },
                        label = { Text("Phone (optional)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        vm.saveContact(c.copy(name = name.trim(), phone = phone.trim()))
                        editContact = null
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editContact = null }) { Text("Cancel") } },
        )
    }
}
