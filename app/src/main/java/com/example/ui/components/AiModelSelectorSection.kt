package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.RemoteModelOption
import com.example.data.AiProviderType

data class ProviderConnectionUiStatus(
    val isTesting: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val fetchedModels: List<RemoteModelOption> = emptyList(),
)

@Composable
fun AiModelSelectorSection(
    provider: AiProviderType,
    apiKey: String,
    customBaseUrl: String,
    selectedModel: String,
    modelInputTag: String,
    connectionStatus: ProviderConnectionUiStatus,
    onTestAndFetch: () -> Unit,
    onSelectModel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showOnlyImageModels by remember(provider) { mutableStateOf(true) }
    var searchQuery by remember(provider) { mutableStateOf("") }
    var showManualInput by remember(provider) { mutableStateOf(false) }

    val canTest = !connectionStatus.isTesting &&
        apiKey.isNotBlank() &&
        (provider != AiProviderType.CUSTOM_BYOK || customBaseUrl.trim().startsWith("https://"))

    val fallbackPresets = remember(provider) { defaultPresetsFor(provider) }
    val rawModels = remember(connectionStatus.fetchedModels, fallbackPresets) {
        connectionStatus.fetchedModels.ifEmpty { fallbackPresets }
    }
    val hasImageSubset = remember(rawModels) {
        rawModels.any { it.isRecommendedImageModel } && rawModels.any { !it.isRecommendedImageModel }
    }

    val filteredModels = remember(rawModels, showOnlyImageModels, hasImageSubset, searchQuery) {
        val base = if (hasImageSubset && showOnlyImageModels) {
            rawModels.filter { it.isRecommendedImageModel }
        } else {
            rawModels
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            base
        } else {
            base.filter {
                it.id.lowercase().contains(q) || it.displayName.lowercase().contains(q)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        FilledTonalButton(
            onClick = onTestAndFetch,
            enabled = canTest,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("test_fetch_models_button"),
        ) {
            if (connectionStatus.isTesting) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Testing key & fetching models…")
            } else {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Key & Fetch Models")
            }
        }

        AnimatedVisibility(visible = !connectionStatus.message.isNullOrBlank()) {
            val msg = connectionStatus.message.orEmpty()
            val containerColor = if (connectionStatus.isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            }
            val contentColor = if (connectionStatus.isError) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = containerColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .testTag("ai_connection_status_banner"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = if (connectionStatus.isError) {
                            Icons.Filled.ErrorOutline
                        } else {
                            Icons.Filled.CheckCircle
                        },
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (connectionStatus.fetchedModels.isNotEmpty()) {
                    "FETCHED MODELS (${filteredModels.size})"
                } else {
                    "RECOMMENDED MODELS"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (hasImageSubset) {
                KromellFilterPill(
                    selected = !showOnlyImageModels,
                    label = if (showOnlyImageModels) "Show all (${rawModels.size})" else "Image only",
                    onClick = { showOnlyImageModels = !showOnlyImageModels },
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    unselectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
            }
        }

        if (connectionStatus.fetchedModels.isEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap \"Test Key & Fetch Models\" above to load models available on your account, or pick a preset below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (rawModels.size > 6) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter models…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("model_search_input"),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredModels.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (searchQuery.isNotBlank()) {
                        "No models match \"$searchQuery\"."
                    } else {
                        "No models returned. You can enter a model ID manually below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            val listHeight = (filteredModels.size.coerceIn(1, 4) * 66).dp
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(listHeight),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(
                    items = filteredModels,
                    key = { it.id },
                ) { option ->
                    val isSelected = selectedModel.trim() == option.id
                    ModelOptionRow(
                        option = option,
                        selected = isSelected,
                        onClick = { onSelectModel(option.id) },
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Active: ${selectedModel.ifBlank { provider.defaultImageModel }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { showManualInput = !showManualInput },
                modifier = Modifier.testTag("toggle_manual_model_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (showManualInput) "Hide custom ID" else "Custom ID")
            }
        }

        AnimatedVisibility(visible = showManualInput) {
            OutlinedTextField(
                value = selectedModel,
                onValueChange = onSelectModel,
                label = { Text("Custom Model ID") },
                placeholder = { Text(provider.defaultImageModel) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .testTag(modelInputTag),
            )
        }
    }
}

@Composable
private fun ModelOptionRow(
    option: RemoteModelOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = if (selected) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("model_option_${option.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (selected) {
                    Icons.Filled.CheckCircle
                } else {
                    Icons.Outlined.RadioButtonUnchecked
                },
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (option.displayName != option.id) {
                    Text(
                        text = option.id,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (option.badge.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (option.isRecommendedImageModel) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = option.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (option.isRecommendedImageModel) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

private fun defaultPresetsFor(provider: AiProviderType): List<RemoteModelOption> = when (provider) {
    AiProviderType.GEMINI_BYOK -> listOf(
        RemoteModelOption("gemini-2.5-flash-image", "Gemini 2.5 Flash Image", "Image", true),
        RemoteModelOption("gemini-3-pro-image-preview", "Gemini 3 Pro Image Preview", "Image", true),
    )
    AiProviderType.OPENAI_BYOK -> listOf(
        RemoteModelOption("gpt-image-1", "gpt-image-1", "Image", true),
        RemoteModelOption("dall-e-3", "dall-e-3", "Image", true),
    )
    AiProviderType.TOGETHER_BYOK -> listOf(
        RemoteModelOption("black-forest-labs/FLUX.1-schnell", "FLUX.1 Schnell", "FLUX", true),
        RemoteModelOption("black-forest-labs/FLUX.1-dev", "FLUX.1 Dev", "FLUX", true),
        RemoteModelOption("black-forest-labs/FLUX.1.1-pro", "FLUX.1.1 Pro", "FLUX", true),
    )
    AiProviderType.XAI_BYOK -> listOf(
        RemoteModelOption("grok-imagine-image-2.0", "grok-imagine-image-2.0", "Image", true),
    )
    AiProviderType.CUSTOM_BYOK -> listOf(
        RemoteModelOption("black-forest-labs/FLUX.1-schnell", "FLUX.1 Schnell", "FLUX", true),
    )
}
