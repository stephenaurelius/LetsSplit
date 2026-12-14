package com.letssplit.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.letssplit.app.logic.Money
import com.letssplit.app.logic.PersonShare
import com.letssplit.app.logic.ShareFormatter
import com.letssplit.app.logic.SplitCalculator
import com.letssplit.app.logic.SplitResult
import com.letssplit.app.model.AppCurrency
import com.letssplit.app.model.Bill
import com.letssplit.app.ui.SplitViewModel
import com.letssplit.app.ui.components.Avatar
import com.letssplit.app.ui.components.PrimaryButton
import com.letssplit.app.ui.components.SecondaryButton
import com.letssplit.app.ui.components.SoftCard
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummaryScreen(vm: SplitViewModel, onBack: () -> Unit, onFinished: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val bill = state.bill
    val result = remember(bill) { SplitCalculator.compute(bill) }
    val context = LocalContext.current
    val profile by vm.profile.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Summary") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shadowElevation = 12.dp) {
                Column(Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryButton(
                            "Share",
                            icon = Icons.Outlined.Share,
                            modifier = Modifier.weight(1f),
                            onClick = { ShareFormatter.share(context, ShareFormatter.format(bill, result, profile.accounts)) },
                        )
                        PrimaryButton(
                            "Save",
                            icon = Icons.Rounded.Done,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                vm.saveToHistory()
                                Toast.makeText(context, "Saved to history", Toast.LENGTH_SHORT).show()
                                onFinished()
                            },
                        )
                    }
                    TextButton(
                        onClick = { vm.reset(); onFinished() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Clear & start over", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
    ) { padding ->
        SummaryContent(bill, result, padding) {
            TitleField(
                value = bill.title,
                placeholder = bill.displayTitle,
                onChange = vm::setTitle,
            )
        }
    }
}

/** Shared by the live summary and saved history entries. */
@Composable
fun SummaryContent(
    bill: Bill,
    result: SplitResult,
    padding: PaddingValues,
    header: @Composable () -> Unit,
) {
    val dec = bill.usesDecimals
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = padding.calculateTopPadding() + 4.dp,
            bottom = padding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                header()
                Spacer(Modifier.height(16.dp))
                Text(
                    "Total bill",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    Money.format(result.grandTotal, dec, bill.currency),
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(Modifier.height(4.dp))
                val extra = if (abs(result.chargesTotal) >= 0.005)
                    " · incl. ${Money.format(result.chargesTotal, dec, bill.currency)} tax/service" else ""
                Text(
                    "${bill.people.size} people · ${bill.items.size} items$extra",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(result.shares, key = { it.person.id }) { share ->
            PersonShareCard(share, dec, bill.currency)
        }
    }
}

@Composable
private fun PersonShareCard(share: PersonShare, decimals: Boolean, currency: AppCurrency) {
    var expanded by rememberSaveable(share.person.id) { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")

    SoftCard {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(share.person.name, share.colorIndex, 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    share.person.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${share.lines.size} ${if (share.lines.size == 1) "item" else "items"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                Money.format(share.total, decimals, currency),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Hide details" else "Show details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.rotate(rotation),
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                share.lines.forEach { line ->
                    val suffix = if (line.splitCount > 1) "  ·  1/${line.splitCount}" else ""
                    DetailRow(line.label + suffix, Money.format(line.amount, decimals, currency))
                }
                if (abs(share.chargesShare) >= 0.005) {
                    DetailRow("Tax, service & discounts", Money.format(share.chargesShare, decimals, currency))
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TitleField(value: String, placeholder: String, onChange: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = value,
            onValueChange = { onChange(it.take(40)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    inner()
                }
            },
        )
        Icon(
            Icons.Outlined.Edit,
            contentDescription = "Rename bill",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}
