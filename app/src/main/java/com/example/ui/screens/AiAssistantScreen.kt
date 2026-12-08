package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.LocalizationProvider
import com.example.ui.components.AiThinkingWaveDots
import com.example.ui.components.ListingMarketplaceCard
import com.example.ui.components.PulsingBeaconDot
import com.example.ui.components.rememberVoiceInputLauncher
import com.example.ui.components.scrollFocusMotion
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import com.example.ui.viewmodel.ListingWithDistance
import com.example.ui.viewmodel.MarketplaceUiState

@Composable
fun AiAssistantScreen(
    state: MarketplaceUiState,
    initialPrompt: String?,
    onBack: (() -> Unit)? = null,
    onRunAiQuery: (String) -> Unit,
    onOpenListingDetail: (Long) -> Unit,
    onQuickBookOrCart: (Long, Boolean) -> Unit,
    onOpenChat: (Long, String) -> Unit,
    onToggleWishlist: (Long) -> Unit,
    onOpenIntegrations: () -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    var query by remember(initialPrompt) { mutableStateOf(initialPrompt.orEmpty()) }
    val listState = rememberLazyListState()

    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            onRunAiQuery(initialPrompt)
        }
    }

    val launchVoice = rememberVoiceInputLauncher(
        onTextRecognized = { spoken ->
            query = spoken
            onRunAiQuery(spoken)
        },
        onPermissionDenied = { },
        promptHindi = isHindi
    )

    val quickPrompts = if (isHindi) {
        listOf(
            "बिलासपुर में 2BHK किराए का घर चाहिए",
            "पास में होटल कमरा और रेस्टोरेंट दिखाएं",
            "कल बिलासपुर में ड्राइवर चाहिए",
            "5 km के अंदर प्लंबर या नर्स खोजें",
            "खेती के लिए ट्रैक्टर चाहिए"
        )
    } else {
        listOf(
            "Find a 2BHK rental house in Bilaspur",
            "Best hotel rooms & family restaurants nearby",
            "I need a driver tomorrow in Bilaspur",
            "Find a plumber or nurse within 5 km",
            "Find a tractor for my farm"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("ai_assistant_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "ai_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (onBack != null) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("ai_back_btn")) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (isHindi) "वापस" else "Back"
                                )
                            }
                        }
                        Text(
                            text = strings.assistantTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Clean Brizlo Smart AI pill
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = EmeraldSuccessContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            PulsingBeaconDot(color = EmeraldSuccess, sizeDp = 12f)
                            Text(
                                text = if (isHindi) "BharatGo स्मार्ट AI गाइड तैयार है — बोलकर या लिखकर खोजें"
                                else "BharatGo Smart AI ready — ask by voice or text",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldSuccess,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenIntegrations) {
                                Text(if (isHindi) "स्थिति" else "Status")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(if (isHindi) "हिंदी या अंग्रेज़ी में पूछें" else "Ask in natural language (English / Hindi)") },
                        placeholder = { Text(if (isHindi) "जैसे: किराए का घर, होटल, रेस्टोरेंट या ड्राइवर खोजें" else "e.g. Find rental home, hotel, restaurant or driver") },
                        trailingIcon = {
                            Row {
                                IconButton(onClick = launchVoice, modifier = Modifier.testTag("ai_voice_btn")) {
                                    Icon(Icons.Filled.Mic, contentDescription = if (isHindi) "बोलकर लिखें" else "Voice input", tint = MaterialTheme.colorScheme.secondary)
                                }
                                IconButton(
                                    onClick = { onRunAiQuery(query) },
                                    modifier = Modifier.testTag("ai_send_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = if (isHindi) "खोजें" else "Search with AI", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_query_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPrompts) { sample ->
                            SuggestionChip(
                                onClick = {
                                    query = sample
                                    onRunAiQuery(sample)
                                },
                                label = { Text(sample, maxLines = 1) }
                            )
                        }
                    }
                }
            }

            if (state.isAiSearching && state.aiResponse == null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AiThinkingWaveDots()
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (isHindi) "आपके आसपास सही विकल्प खोज रहे हैं..." else "Finding best matches nearby...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            state.aiResponse?.let { res ->
                item(key = "ai_summary") {
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    if (isHindi) "BharatGo स्मार्ट सुझाव" else "BharatGo Smart Matches",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                if (res.isAiStreaming || state.isAiSearching) {
                                    AiThinkingWaveDots()
                                }
                            }
                            Text(res.summaryMessage, style = MaterialTheme.typography.bodyMedium)

                            res.aiErrorMessage?.let { errText ->
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isHindi) "Gemini नोट: $errText (नीचे असली डेटाबेस परिणाम दिखाए गए हैं)"
                                        else "Gemini note: $errText (Real database matches shown below)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            // Parsed structured intent chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                res.parsedIntent.detectedModule?.let {
                                    item { AssistChip(onClick = {}, label = { Text("${if (isHindi) "श्रेणी" else "Module"}: ${it.displayTitle(isHindi)}") }) }
                                }
                                res.parsedIntent.detectedLocationName?.let {
                                    item { AssistChip(onClick = {}, label = { Text("${if (isHindi) "स्थान" else "Area"}: $it") }) }
                                }
                                res.parsedIntent.maxRadiusKm?.let {
                                    item { AssistChip(onClick = {}, label = { Text("${if (isHindi) "दायरा" else "Radius"}: ${it.toInt()} km") }) }
                                }
                                res.parsedIntent.detectedTimeWindow?.let {
                                    item { AssistChip(onClick = {}, label = { Text("${if (isHindi) "समय" else "Schedule"}: $it") }) }
                                }
                                res.parsedIntent.maxBudgetInr?.let {
                                    item { AssistChip(onClick = {}, label = { Text("${if (isHindi) "बजट" else "Budget"} ≤ ₹${it.toInt()}") }) }
                                }
                            }
                        }
                    }
                }

                items(res.matches, key = { "ai_match_${it.listing.id}" }) { match ->
                    ListingMarketplaceCard(
                        item = ListingWithDistance(match.listing, match.distanceKm),
                        isWishlisted = match.listing.id in state.wishlistIds,
                        isHindi = isHindi,
                        onToggleWishlist = { onToggleWishlist(match.listing.id) },
                        onOpenDetail = { onOpenListingDetail(match.listing.id) },
                        onQuickAction = {
                            onQuickBookOrCart(
                                match.listing.id,
                                match.listing.moduleId == MarketplaceModule.BUY_SELL.id
                            )
                        },
                        onChat = { onOpenChat(match.listing.id, "listing_${match.listing.id}") },
                        modifier = Modifier.scrollFocusMotion(listState, "ai_match_${match.listing.id}")
                    )
                }
            }
        }
    }
}
