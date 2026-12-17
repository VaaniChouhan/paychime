package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AllowedAppEntity
import com.example.data.local.AllowedContactEntity
import com.example.data.local.AppCategory
import com.example.data.local.ContactFilterMode
import com.example.util.DiscoverableApp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FiltersScreen(
    uiState: PayChimeUiState,
    onSetAppEnabled: (String, Boolean) -> Unit,
    onSetAppUpiOnly: (String, Boolean) -> Unit,
    onAddApp: (packageName: String, displayName: String, category: AppCategory, upiOnly: Boolean) -> Unit,
    onRemoveApp: (String) -> Unit,
    onAddContact: (String, String) -> Unit,
    onSetContactEnabled: (Long, Boolean) -> Unit,
    onDeleteContact: (Long) -> Unit,
    onSetContactFilterMode: (ContactFilterMode) -> Unit,
    onSetUpiBypassContactFilter: (Boolean) -> Unit,
    onSetReceivedPaymentsOnly: (Boolean) -> Unit,
    onSetBlockPromoAndOtp: (Boolean) -> Unit,
    onSetMinimumAmountRupees: (Int) -> Unit,
    onSetBlockedKeywords: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddAppSheet by rememberSaveable { mutableStateOf(false) }

    val installedMap = remember(uiState.discoverableApps) {
        uiState.discoverableApps.associateBy { it.packageName }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "subtab_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Allowed Apps & Smart Filters",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedSubTab == 0,
                            onClick = { selectedSubTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("filters_tab_apps")
                        ) {
                            Text("Allowed Apps (${uiState.allowedApps.count { it.isEnabled }})")
                        }
                        SegmentedButton(
                            selected = selectedSubTab == 1,
                            onClick = { selectedSubTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("filters_tab_contacts")
                        ) {
                            Text("Contacts & UPI Rules")
                        }
                    }
                }
            }

            if (selectedSubTab == 0) {
                item(key = "apps_action_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Only enabled apps are read aloud",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { showAddAppSheet = true },
                            modifier = Modifier.testTag("open_add_app_sheet_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.cd_add_app),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add App")
                        }
                    }
                }

                items(
                    items = uiState.allowedApps,
                    key = { it.packageName }
                ) { app ->
                    AllowedAppCard(
                        app = app,
                        isInstalled = installedMap[app.packageName]?.isInstalled == true,
                        onToggleEnabled = { onSetAppEnabled(app.packageName, it) },
                        onToggleUpiOnly = { onSetAppUpiOnly(app.packageName, it) },
                        onRemove = { onRemoveApp(app.packageName) }
                    )
                }
            } else {
                item(key = "upi_rules_card") {
                    UpiRulesCard(
                        receivedOnly = uiState.settings.receivedPaymentsOnly,
                        blockPromoAndOtp = uiState.settings.blockPromoAndOtp,
                        minimumAmount = uiState.settings.minimumAmountRupees,
                        blockedKeywords = uiState.settings.blockedKeywords,
                        onSetReceivedOnly = onSetReceivedPaymentsOnly,
                        onSetBlockPromo = onSetBlockPromoAndOtp,
                        onSetMinAmount = onSetMinimumAmountRupees,
                        onSetBlockedKeywords = onSetBlockedKeywords
                    )
                }

                item(key = "contact_filter_header") {
                    ContactFilterHeaderCard(
                        mode = uiState.settings.contactFilterMode,
                        upiBypass = uiState.settings.upiBypassContactFilter,
                        onSetMode = onSetContactFilterMode,
                        onSetUpiBypass = onSetUpiBypassContactFilter,
                        onAddContact = onAddContact
                    )
                }

                if (uiState.allowedContacts.isEmpty()) {
                    item(key = "empty_contacts") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Text(
                                text = "No specific contacts added yet. Add names like \"Mom\" or \"Rahul\" above to whitelist specific callers or senders.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = uiState.allowedContacts,
                        key = { it.id }
                    ) { contact ->
                        AllowedContactRow(
                            contact = contact,
                            onToggle = { onSetContactEnabled(contact.id, it) },
                            onDelete = { onDeleteContact(contact.id) }
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAddAppSheet) {
        AddAppBottomSheet(
            discoverableApps = uiState.discoverableApps,
            existingPackages = uiState.allowedApps.map { it.packageName }.toSet(),
            onDismiss = { showAddAppSheet = false },
            onAddApp = { pkg, name, category, upiOnly ->
                onAddApp(pkg, name, category, upiOnly)
                showAddAppSheet = false
            }
        )
    }
}

@Composable
private fun AllowedAppCard(
    app: AllowedAppEntity,
    isInstalled: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleUpiOnly: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (app.isEnabled) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (app.category == AppCategory.UPI || app.category == AppCategory.BANKING) {
                        Icons.Default.CurrencyRupee
                    } else {
                        Icons.Default.Apps
                    },
                    contentDescription = null,
                    tint = if (app.isEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = app.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isInstalled) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ) {
                            Text(
                                text = if (isInstalled) "Installed" else app.category.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isInstalled) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = app.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("app_switch_${app.packageName}")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = app.upiOnly,
                    onClick = { onToggleUpiOnly(!app.upiOnly) },
                    label = { Text(if (app.upiOnly) "UPI Alerts Only" else "All App Notifications") },
                    leadingIcon = if (app.upiOnly) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    modifier = Modifier.testTag("app_upi_only_${app.packageName}")
                )

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("remove_app_${app.packageName}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_remove_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpiRulesCard(
    receivedOnly: Boolean,
    blockPromoAndOtp: Boolean,
    minimumAmount: Int,
    blockedKeywords: String,
    onSetReceivedOnly: (Boolean) -> Unit,
    onSetBlockPromo: (Boolean) -> Unit,
    onSetMinAmount: (Int) -> Unit,
    onSetBlockedKeywords: (String) -> Unit
) {
    var keywordDraft by rememberSaveable { mutableStateOf(blockedKeywords) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "UPI Smart Filters",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            SettingToggleRow(
                title = "Received Payments Only",
                subtitle = "Skip outgoing payments you send to others",
                checked = receivedOnly,
                onCheckedChange = onSetReceivedOnly,
                testTag = "rule_received_only_switch"
            )

            HorizontalDivider()

            SettingToggleRow(
                title = "Block Promos & OTP Alerts",
                subtitle = "Ignore cashback offers, scratch cards, loans & OTPs",
                checked = blockPromoAndOtp,
                onCheckedChange = onSetBlockPromo,
                testTag = "rule_block_promo_switch"
            )

            HorizontalDivider()

            Text(
                text = "Minimum Amount to Announce",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0 to "Any", 10 to "₹10+", 50 to "₹50+", 100 to "₹100+", 500 to "₹500+").forEach { (amt, label) ->
                    FilterChip(
                        selected = minimumAmount == amt,
                        onClick = { onSetMinAmount(amt) },
                        label = { Text(label) }
                    )
                }
            }

            OutlinedTextField(
                value = keywordDraft,
                onValueChange = {
                    keywordDraft = it
                    onSetBlockedKeywords(it)
                },
                label = { Text("Blocked Keywords (comma-separated)") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("blocked_keywords_input")
            )
        }
    }
}

@Composable
private fun ContactFilterHeaderCard(
    mode: ContactFilterMode,
    upiBypass: Boolean,
    onSetMode: (ContactFilterMode) -> Unit,
    onSetUpiBypass: (Boolean) -> Unit,
    onAddContact: (String, String) -> Unit
) {
    var contactName by rememberSaveable { mutableStateOf("") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Allowed Contacts",
                style = MaterialTheme.typography.titleMedium
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ContactFilterMode.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = mode == option,
                        onClick = { onSetMode(option) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ContactFilterMode.entries.size
                        ),
                        modifier = Modifier.testTag("contact_mode_${option.name.lowercase()}")
                    ) {
                        Text(option.label)
                    }
                }
            }

            SettingToggleRow(
                title = "Always Read UPI Payments",
                subtitle = "Announce incoming money even if sender isn't saved in contacts",
                checked = upiBypass,
                onCheckedChange = onSetUpiBypass,
                testTag = "upi_bypass_contacts_switch"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = contactName,
                    onValueChange = { contactName = it },
                    label = { Text("Contact or Sender Name") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_contact_input")
                )
                Button(
                    onClick = {
                        if (contactName.isNotBlank()) {
                            onAddContact(contactName, "")
                            contactName = ""
                        }
                    },
                    modifier = Modifier.testTag("add_contact_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = stringResource(R.string.cd_add_contact),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }
    }
}

@Composable
private fun AllowedContactRow(
    contact: AllowedContactEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = contact.name,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = contact.isEnabled,
                onCheckedChange = onToggle
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_remove_item)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddAppBottomSheet(
    discoverableApps: List<DiscoverableApp>,
    existingPackages: Set<String>,
    onDismiss: () -> Unit,
    onAddApp: (packageName: String, displayName: String, category: AppCategory, upiOnly: Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customPackage by rememberSaveable { mutableStateOf("") }
    var customName by rememberSaveable { mutableStateOf("") }
    var customUpiOnly by rememberSaveable { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Add App to Voice Reader",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("App Display Name (e.g. HDFC PayZapp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = customPackage,
                    onValueChange = { customPackage = it },
                    label = { Text("Package Name (e.g. com.hdfcbank.payzapp)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = customUpiOnly,
                        onClick = { customUpiOnly = !customUpiOnly },
                        label = { Text("UPI Transactions Only") }
                    )
                    Button(
                        onClick = {
                            if (customPackage.isNotBlank()) {
                                onAddApp(
                                    customPackage.trim(),
                                    customName.trim().ifBlank { customPackage.trim() },
                                    if (customUpiOnly) AppCategory.UPI else AppCategory.OTHER,
                                    customUpiOnly
                                )
                            }
                        },
                        enabled = customPackage.isNotBlank()
                    ) {
                        Text("Add Custom")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Popular UPI & Messaging Apps",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val candidates = discoverableApps.filter { it.packageName !in existingPackages }
            items(candidates, key = { it.packageName }) { app ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.displayName,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (app.isInstalled) "Installed • ${app.packageName}" else app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                onAddApp(
                                    app.packageName,
                                    app.displayName,
                                    app.category,
                                    app.category != AppCategory.MESSAGING
                                )
                            }
                        ) {
                            Text("Add")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
