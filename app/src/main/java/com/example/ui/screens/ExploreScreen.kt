package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.catalog.MarketplaceModule
import com.example.core.localization.LocalizationProvider
import com.example.ui.components.ListingMarketplaceCard
import com.example.ui.components.rememberVoiceInputLauncher
import com.example.ui.components.scrollFocusMotion
import com.example.ui.viewmodel.MarketplaceUiState

@Composable
fun ExploreScreen(
    state: MarketplaceUiState,
    onSearchChange: (String) -> Unit,
    onSelectModule: (MarketplaceModule?) -> Unit,
    onSelectSubcategory: (String?) -> Unit,
    onSetMaxPrice: (Double?) -> Unit,
    onSetCodOnly: (Boolean) -> Unit,
    onOpenLocationPicker: () -> Unit,
    onOpenListingDetail: (Long) -> Unit,
    onQuickBookOrCart: (Long, Boolean) -> Unit,
    onOpenChat: (Long, String) -> Unit,
    onToggleWishlist: (Long) -> Unit,
    onOpenCreateListing: () -> Unit
) {
    val strings = LocalizationProvider.getStrings(state.settings.language)
    val isHindi = strings.isHindi
    val listState = rememberLazyListState()
    val launchVoice = rememberVoiceInputLauncher(
        onTextRecognized = { onSearchChange(it) },
        onPermissionDenied = { },
        promptHindi = isHindi
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Search + Location Header
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(strings.exploreTitle, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                AssistChip(
                    onClick = onOpenLocationPicker,
                    label = { Text("${state.settings.selectedLocation.cityOrVillage} • ${state.settings.searchRadius.display(isHindi)}") },
                    leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Row {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Filled.Clear, contentDescription = if (isHindi) "साफ़ करें" else "Clear")
                            }
                        }
                        IconButton(onClick = launchVoice) {
                            Icon(Icons.Filled.Mic, contentDescription = if (isHindi) "बोलकर खोजें" else "Voice search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )

            // Module Filter Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedModuleFilter == null,
                        onClick = { onSelectModule(null) },
                        label = { Text(if (isHindi) "सभी श्रेणियां" else "All Modules") }
                    )
                }
                items(MarketplaceModule.entries) { mod ->
                    FilterChip(
                        selected = state.selectedModuleFilter == mod,
                        onClick = { onSelectModule(if (state.selectedModuleFilter == mod) null else mod) },
                        label = { Text(mod.displayTitle(isHindi)) }
                    )
                }
            }

            // Subcategory Strip when module chosen
            state.selectedModuleFilter?.let { mod ->
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = state.selectedSubcategoryFilter == null,
                            onClick = { onSelectSubcategory(null) },
                            label = { Text(if (isHindi) "सभी (${mod.displayTitle(true)})" else "All ${mod.titleEn}") }
                        )
                    }
                    items(mod.subcategories) { sub ->
                        FilterChip(
                            selected = state.selectedSubcategoryFilter == sub,
                            onClick = { onSelectSubcategory(if (state.selectedSubcategoryFilter == sub) null else sub) },
                            label = { Text(sub) }
                        )
                    }
                }
            }

            // Price & COD quick filters
            val priceCaps = if (isHindi) {
                listOf(500.0 to "₹500 तक", 1500.0 to "₹1,500 तक", 5000.0 to "₹5,000 तक")
            } else {
                listOf(500.0 to "Under ₹500", 1500.0 to "Under ₹1,500", 5000.0 to "Under ₹5,000")
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.codOnlyFilter,
                        onClick = { onSetCodOnly(!state.codOnlyFilter) },
                        label = { Text(strings.codEligibleLabel) },
                        leadingIcon = { Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                priceCaps.forEach { (cap, label) ->
                    item {
                        FilterChip(
                            selected = state.maxPriceFilter == cap,
                            onClick = { onSetMaxPrice(if (state.maxPriceFilter == cap) null else cap) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        HorizontalDivider()

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("explore_results_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.filteredListings.isEmpty()) {
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Filled.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(strings.emptyListingsTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                strings.emptyListingsBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = onOpenCreateListing) {
                                Text(strings.quickPublishCta)
                            }
                        }
                    }
                }
            } else {
                items(state.filteredListings, key = { "explore_${it.listing.id}" }) { item ->
                    ListingMarketplaceCard(
                        item = item,
                        isWishlisted = item.listing.id in state.wishlistIds,
                        isHindi = isHindi,
                        onToggleWishlist = { onToggleWishlist(item.listing.id) },
                        onOpenDetail = { onOpenListingDetail(item.listing.id) },
                        onQuickAction = {
                            onQuickBookOrCart(
                                item.listing.id,
                                item.listing.moduleId == MarketplaceModule.BUY_SELL.id
                            )
                        },
                        onChat = { onOpenChat(item.listing.id, "listing_${item.listing.id}") },
                        modifier = Modifier.scrollFocusMotion(listState, "explore_${item.listing.id}")
                    )
                }
            }
        }
    }
}
