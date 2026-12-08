package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.catalog.MarketplaceCompliance
import com.example.core.localization.LocalizationProvider
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.viewmodel.MarketplaceUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    listingId: Long,
    threadKey: String,
    state: MarketplaceUiState,
    onBack: () -> Unit,
    onSendMessage: (Long, String, String) -> Unit,
    onReportMessage: (Long) -> Unit,
    onBlockOwner: (String) -> Unit
) {
    val isHindi = LocalizationProvider.getStrings(state.settings.language).isHindi
    val listing = state.allListings.firstOrNull { it.id == listingId }
    val messages = state.allChats.filter { it.threadKey == threadKey }
    var draft by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(listing?.title ?: (if (isHindi) "बातचीत" else "Conversation"), maxLines = 1, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isHindi) "सुरक्षित गोपनीय चैट • ${listing?.ownerName ?: "पार्टनर"}" else "Masked-privacy chat • ${listing?.ownerName ?: "Partner"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back")
                    }
                },
                actions = {
                    listing?.let {
                        TextButton(onClick = { onBlockOwner(it.ownerName) }) {
                            Text(if (isHindi) "ब्लॉक" else "Block")
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp, modifier = Modifier.navigationBarsPadding().imePadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text(if (isHindi) "सुरक्षित संदेश लिखें (फ़ोन/ईमेल स्वतः छुपेंगे)..." else "Message safely (phone/email auto-masked)...") },
                        modifier = Modifier.weight(1f).testTag("chat_input"),
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true
                    )
                    FilledIconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(listingId, threadKey, draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier.size(48.dp).testTag("chat_send_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = if (isHindi) "भेजें" else "Send")
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(color = AmberWarningContainer, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        text = if (isHindi) "सुरक्षा कवच: आपकी गोपनीयता के लिए चैट में लिखे फ़ोन नंबर व ईमेल अपने आप छिपा दिए जाते हैं।"
                        else "Safety Guard: Phone numbers & emails shared in chat are automatically masked to protect user privacy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberWarning,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            items(messages, key = { it.id }) { msg ->
                val isSelf = msg.senderName == state.userProfile.displayName
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isSelf) Alignment.End else Alignment.Start
                ) {
                    Surface(
                        color = if (isSelf) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${msg.senderName} (${msg.senderRole})", style = MaterialTheme.typography.labelSmall)
                            Text(msg.messageText, style = MaterialTheme.typography.bodyMedium)
                            if (msg.isReported) {
                                Text(if (isHindi) "जांच के लिए रिपोर्ट किया गया" else "Reported for review", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            } else {
                                TextButton(
                                    onClick = { onReportMessage(msg.id) },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(if (isHindi) "रिपोर्ट" else "Report", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputesAndLegalScreen(
    state: MarketplaceUiState,
    onBack: () -> Unit,
    onFileDispute: (Long, String, String, String) -> Unit,
    onSaveLegalNote: (String) -> Unit,
    onClearPrivacyData: () -> Unit = {}
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    var ticketSubject by remember { mutableStateOf("") }
    var ticketDetails by remember { mutableStateOf("") }
    var ticketType by remember { mutableStateOf("GRIEVANCE") }
    var editableLegal by remember(state.settings.editableLegalOverride) {
        mutableStateOf(state.settings.editableLegalOverride)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isHindi) "सुरक्षा, विवाद और कानून" else "Safety, Disputes & Legal") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isHindi) "वापस" else "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isHindi) "गोपनीयता कवच और डेटा नियंत्रण (DPDP सुरक्षित)"
                            else "Privacy Shield & Data Control (DPDP Compliant)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (isHindi) {
                                "• बिना लॉगिन सिस्टम: पासवर्ड, बैंक पिन या अनावश्यक मोबाइल डेटा ट्रैक नहीं किया जाता।\n" +
                                "• ऑटो नंबर मास्किंग: चैट में लिखे फ़ोन नंबर व ईमेल अपने आप छिपा दिए जाते हैं।\n" +
                                "• न्यूनतम अनुमतियां: फ़ोटो केवल Android Photo Picker से चुने जाते हैं; कोई विज्ञापन ट्रैकर SDK नहीं है।"
                            } else {
                                "• Zero Login Wall: No forced sign-in, password tracking, or ad-network trackers.\n" +
                                "• Auto Contact Masking: Phone numbers and emails in chat are automatically redacted.\n" +
                                "• Minimal Permissions: Zero-permission Android Photo Picker & optional location/notifications."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        OutlinedButton(
                            onClick = onClearPrivacyData,
                            modifier = Modifier.fillMaxWidth().testTag("clear_privacy_data_btn")
                        ) {
                            Text(if (isHindi) "खोज इतिहास और निजी प्रोफ़ाइल डेटा साफ़ करें" else "Clear Search History & Private Profile Data")
                        }
                    }
                }
            }

            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (isHindi) "भारत आपातकालीन और शिकायत हेल्पलाइन" else "India Emergency & Grievance Helplines", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (isHindi) "आपातकालीन: 112 • महिला हेल्पलाइन: 1091 • साइबर फ्रॉड: 1930 • राष्ट्रीय उपभोक्ता हेल्पलाइन: 1915"
                            else "Emergency: 112 • Women Helpline: 1091 • Cyber Fraud: 1930 • National Consumer Helpline: 1915",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (isHindi) "शिकायत / विवाद टिकट दर्ज करें" else "Submit Grievance / Dispute Ticket", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("GRIEVANCE", "REFUND_DISPUTE", "DELIVERY_DISPUTE").forEach { t ->
                                val lbl = if (isHindi) when (t) {
                                    "GRIEVANCE" -> "शिकायत"
                                    "REFUND_DISPUTE" -> "रिफंड विवाद"
                                    else -> "डिलीवरी विवाद"
                                } else t.replace("_", " ")
                                FilterChip(selected = ticketType == t, onClick = { ticketType = t }, label = { Text(lbl) })
                            }
                        }
                        OutlinedTextField(value = ticketSubject, onValueChange = { ticketSubject = it }, label = { Text(if (isHindi) "विषय" else "Subject") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = ticketDetails, onValueChange = { ticketDetails = it }, label = { Text(if (isHindi) "विवरण" else "Details") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                if (ticketSubject.isNotBlank()) {
                                    onFileDispute(0L, ticketType, ticketSubject, ticketDetails)
                                    ticketSubject = ""
                                    ticketDetails = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (isHindi) "टिकट दर्ज करें" else "Log Ticket") }
                    }
                }
            }

            if (state.disputes.isNotEmpty()) {
                item { Text(if (isHindi) "आपके टिकट व विवाद (${state.disputes.size})" else "Your Tickets & Disputes (${state.disputes.size})", style = MaterialTheme.typography.titleMedium) }
                items(state.disputes) { d ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("#${d.id} [${d.ticketType}] • ${d.status}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(d.subject, style = MaterialTheme.typography.titleSmall)
                            Text(d.details, style = MaterialTheme.typography.bodySmall)
                            if (d.resolutionNote.isNotBlank()) {
                                Text(if (isHindi) "एडमिन समाधान: ${d.resolutionNote}" else "Admin resolution: ${d.resolutionNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
            }

            item { Text(strings.legalComplianceTitle, style = MaterialTheme.typography.titleLarge) }
            items(MarketplaceCompliance.editablePolicies) { policy ->
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(policy.title, style = MaterialTheme.typography.titleSmall)
                        Text(policy.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = editableLegal,
                    onValueChange = { editableLegal = it },
                    label = { Text(if (isHindi) "कस्टम कानूनी / समीक्षा नोट (संपादन योग्य)" else "Custom Legal / Counsel Review Notes (Editable)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onSaveLegalNote(editableLegal) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isHindi) "कानूनी नीति सहेजें" else "Save Legal Policy Note")
                }
            }
        }
    }
}
