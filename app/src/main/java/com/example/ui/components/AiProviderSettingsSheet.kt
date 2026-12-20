package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderConfig
import com.example.data.AiProviderType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProviderSettingsSheet(
    currentConfig: AiProviderConfig,
    isSaving: Boolean,
    onSaveConfig: (AiProviderConfig) -> Unit,
    onClearKey: (AiProviderType) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedProvider by remember(currentConfig) { mutableStateOf(currentConfig.activeProvider) }
    var geminiKey by remember(currentConfig) { mutableStateOf(currentConfig.geminiApiKey) }
    var geminiModel by remember(currentConfig) { mutableStateOf(currentConfig.geminiModel) }
    var openAiKey by remember(currentConfig) { mutableStateOf(currentConfig.openAiApiKey) }
    var openAiModel by remember(currentConfig) { mutableStateOf(currentConfig.openAiModel) }
    var customBaseUrl by remember(currentConfig) { mutableStateOf(currentConfig.customBaseUrl) }
    var customKey by remember(currentConfig) { mutableStateOf(currentConfig.customApiKey) }
    var customModel by remember(currentConfig) { mutableStateOf(currentConfig.customModel) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "AI Engine & BYOK",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Use built-in Firebase AI Logic or connect your own API key to generate and remix wallpapers without a Firebase Blaze plan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            AiProviderType.entries.forEach { provider ->
                val isSelected = provider == selectedProvider
                val hasKey = when (provider) {
                    AiProviderType.FIREBASE_AI_LOGIC -> true
                    AiProviderType.GEMINI_BYOK -> geminiKey.isNotBlank()
                    AiProviderType.OPENAI_BYOK -> openAiKey.isNotBlank()
                    AiProviderType.CUSTOM_BYOK -> customKey.isNotBlank() && customBaseUrl.startsWith("https://")
                }

                Surface(
                    onClick = { selectedProvider = provider },
                    shape = RoundedCornerShape(22.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("provider_option_${provider.name.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (hasKey) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                        ),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = provider.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                ) {
                                    Text(
                                        text = provider.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = provider.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected provider",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (selectedProvider) {
                AiProviderType.FIREBASE_AI_LOGIC -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Uses gemini-nano-banana-2.1 via Firebase App Check (zero API key inside the app). If your Firebase project is on the Spark free plan, switch to Gemini API above with a Google AI Studio key instead.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
                AiProviderType.GEMINI_BYOK -> {
                    SecretKeyField(
                        label = "Gemini API Key",
                        placeholder = "AIza...",
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        testTag = "gemini_key_input",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ModelPresetChips(
                        presets = listOf("gemini-2.5-flash-image", "gemini-3-pro-image-preview"),
                        selected = geminiModel,
                        onSelect = { geminiModel = it },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = geminiModel,
                        onValueChange = { geminiModel = it },
                        label = { Text("Image Model ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_model_input"),
                    )
                    if (geminiKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ClearKeyRow(
                            isSaving = isSaving,
                            onClear = {
                                geminiKey = ""
                                onClearKey(AiProviderType.GEMINI_BYOK)
                            },
                        )
                    }
                }
                AiProviderType.OPENAI_BYOK -> {
                    SecretKeyField(
                        label = "OpenAI API Key",
                        placeholder = "sk-...",
                        value = openAiKey,
                        onValueChange = { openAiKey = it },
                        testTag = "openai_key_input",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ModelPresetChips(
                        presets = listOf("gpt-image-1", "dall-e-3"),
                        selected = openAiModel,
                        onSelect = { openAiModel = it },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = openAiModel,
                        onValueChange = { openAiModel = it },
                        label = { Text("Image Model ID") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("openai_model_input"),
                    )
                    if (openAiKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ClearKeyRow(
                            isSaving = isSaving,
                            onClear = {
                                openAiKey = ""
                                onClearKey(AiProviderType.OPENAI_BYOK)
                            },
                        )
                    }
                }
                AiProviderType.CUSTOM_BYOK -> {
                    OutlinedTextField(
                        value = customBaseUrl,
                        onValueChange = { customBaseUrl = it },
                        label = { Text("HTTPS Base URL") },
                        placeholder = { Text("https://api.together.xyz/v1") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_url_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SecretKeyField(
                        label = "API Key",
                        placeholder = "Bearer token / API key",
                        value = customKey,
                        onValueChange = { customKey = it },
                        testTag = "custom_key_input",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customModel,
                        onValueChange = { customModel = it },
                        label = { Text("Model ID") },
                        placeholder = { Text("black-forest-labs/FLUX.1-schnell") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_model_input"),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Calls POST {baseUrl}/images/generations and supports b64_json or image URL responses. Text-to-image only.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (customKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ClearKeyRow(
                            isSaving = isSaving,
                            onClear = {
                                customKey = ""
                                onClearKey(AiProviderType.CUSTOM_BYOK)
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Keys are encrypted with Android Keystore on this device and sent only to your chosen provider.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSaveConfig(
                            AiProviderConfig(
                                activeProvider = selectedProvider,
                                geminiApiKey = geminiKey.trim(),
                                geminiModel = geminiModel.trim(),
                                openAiApiKey = openAiKey.trim(),
                                openAiModel = openAiModel.trim(),
                                customBaseUrl = customBaseUrl.trim(),
                                customApiKey = customKey.trim(),
                                customModel = customModel.trim(),
                            ),
                        )
                        onDismiss()
                    },
                    enabled = !isSaving,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("save_ai_provider_button"),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Saving…")
                    } else {
                        Text("Save Engine")
                    }
                }
            }
        }
    }
}

@Composable
private fun SecretKeyField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) "Hide API key" else "Show API key",
                )
            }
        },
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}

@Composable
private fun ModelPresetChips(
    presets: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { preset ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelect(preset) },
                label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                shape = CircleShape,
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun ClearKeyRow(
    isSaving: Boolean,
    onClear: () -> Unit,
) {
    OutlinedButton(
        onClick = onClear,
        enabled = !isSaving,
        shape = CircleShape,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        if (isSaving) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.error,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isSaving) "Removing…" else "Remove saved key",
            color = MaterialTheme.colorScheme.error,
        )
    }
}
