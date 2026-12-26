package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiProviderConfig
import com.example.data.AiProviderType
import com.example.data.CustomAiKey

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiProviderSettingsSheet(
    currentConfig: AiProviderConfig,
    isSaving: Boolean,
    connectionStatuses: Map<AiProviderType, ProviderConnectionUiStatus>,
    onTestAndFetchModels: (provider: AiProviderType, apiKey: String, customBaseUrl: String) -> Unit,
    onSaveConfig: (AiProviderConfig) -> Unit,
    onClearKey: (AiProviderType) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var selectedProvider by remember(currentConfig) { mutableStateOf(currentConfig.activeProvider) }
    var geminiKey by remember(currentConfig) { mutableStateOf(currentConfig.geminiApiKey) }
    var geminiModel by remember(currentConfig) { mutableStateOf(currentConfig.geminiModel) }
    var openAiKey by remember(currentConfig) { mutableStateOf(currentConfig.openAiApiKey) }
    var openAiModel by remember(currentConfig) { mutableStateOf(currentConfig.openAiModel) }
    var togetherKey by remember(currentConfig) { mutableStateOf(currentConfig.togetherApiKey) }
    var togetherModel by remember(currentConfig) { mutableStateOf(currentConfig.togetherModel) }
    var xAiKey by remember(currentConfig) { mutableStateOf(currentConfig.xAiApiKey) }
    var xAiModel by remember(currentConfig) { mutableStateOf(currentConfig.xAiModel) }
    var customKeys by remember(currentConfig) {
        mutableStateOf(
            if (currentConfig.customKeys.isNotEmpty()) {
                currentConfig.customKeys
            } else if (currentConfig.customApiKey.isNotBlank()) {
                listOf(
                    CustomAiKey(
                        name = "Custom Key 1",
                        baseUrl = currentConfig.customBaseUrl,
                        apiKey = currentConfig.customApiKey,
                        selectedModel = currentConfig.customModel,
                    ),
                )
            } else {
                listOf(
                    CustomAiKey(
                        name = "Custom Key 1",
                        baseUrl = "",
                        apiKey = "",
                        selectedModel = AiProviderType.CUSTOM_BYOK.defaultImageModel,
                    ),
                )
            },
        )
    }
    var activeCustomKeyId by remember(currentConfig) {
        mutableStateOf(
            currentConfig.activeCustomKeyId.ifBlank {
                customKeys.firstOrNull()?.id.orEmpty()
            },
        )
    }
    var promptProvider by remember(currentConfig) { mutableStateOf(currentConfig.promptProvider) }
    var geminiTextModel by remember(currentConfig) { mutableStateOf(currentConfig.geminiTextModel) }
    var openAiTextModel by remember(currentConfig) { mutableStateOf(currentConfig.openAiTextModel) }
    var togetherTextModel by remember(currentConfig) { mutableStateOf(currentConfig.togetherTextModel) }
    var xAiTextModel by remember(currentConfig) { mutableStateOf(currentConfig.xAiTextModel) }
    var customTextModel by remember(currentConfig) { mutableStateOf(currentConfig.customTextModel) }

    val activeCustomKeyIndex = customKeys.indexOfFirst { it.id == activeCustomKeyId }.let {
        if (it >= 0) it else 0
    }
    val activeCustomKey = customKeys.getOrNull(activeCustomKeyIndex) ?: CustomAiKey()

    val activeStatus = connectionStatuses[selectedProvider] ?: ProviderConnectionUiStatus()

    LaunchedEffect(activeStatus.fetchedModels, selectedProvider) {
        val fetched = activeStatus.fetchedModels
        if (fetched.isNotEmpty()) {
            val currentModel = when (selectedProvider) {
                AiProviderType.GEMINI_BYOK -> geminiModel
                AiProviderType.OPENAI_BYOK -> openAiModel
                AiProviderType.TOGETHER_BYOK -> togetherModel
                AiProviderType.XAI_BYOK -> xAiModel
                AiProviderType.CUSTOM_BYOK -> activeCustomKey.selectedModel
            }.trim()
            if (currentModel.isBlank() || fetched.none { it.id == currentModel }) {
                val recommended = fetched.firstOrNull { it.isRecommendedImageModel } ?: fetched.first()
                when (selectedProvider) {
                    AiProviderType.GEMINI_BYOK -> geminiModel = recommended.id
                    AiProviderType.OPENAI_BYOK -> openAiModel = recommended.id
                    AiProviderType.TOGETHER_BYOK -> togetherModel = recommended.id
                    AiProviderType.XAI_BYOK -> xAiModel = recommended.id
                    AiProviderType.CUSTOM_BYOK -> {
                        customKeys = customKeys.mapIndexed { i, key ->
                            if (i == activeCustomKeyIndex) key.copy(selectedModel = recommended.id) else key
                        }
                    }
                }
            }
        }
    }

    TintaModalBottomSheet(
        onDismissRequest = onDismiss,
        useImePadding = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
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
                text = "Connect your own API key to generate and remix wallpapers. Every user brings their own account—no shared cloud quota.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(18.dp))

            AiProviderType.entries.forEach { provider ->
                val isSelected = provider == selectedProvider
                val hasKey = when (provider) {
                    AiProviderType.GEMINI_BYOK -> geminiKey.isNotBlank()
                    AiProviderType.OPENAI_BYOK -> openAiKey.isNotBlank()
                    AiProviderType.TOGETHER_BYOK -> togetherKey.isNotBlank()
                    AiProviderType.XAI_BYOK -> xAiKey.isNotBlank()
                    AiProviderType.CUSTOM_BYOK -> activeCustomKey.apiKey.isNotBlank() && activeCustomKey.baseUrl.trim().startsWith("https://")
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
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "PROMPT ENGINE FOR ENHANCE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Prompt enhancement needs a text model, not an image model. Leave on Auto to use the active provider, or route enhancement to a different provider.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilterChip(
                    selected = promptProvider == null,
                    onClick = { promptProvider = null },
                    label = { Text("Auto · ${selectedProvider.displayName.substringBefore(" (")}") },
                    leadingIcon = if (promptProvider == null) {
                        {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else null,
                    modifier = Modifier.testTag("prompt_provider_auto"),
                )
                AiProviderType.entries.forEach { provider ->
                    val isPromptProvider = promptProvider == provider
                    FilterChip(
                        selected = isPromptProvider,
                        onClick = { promptProvider = provider },
                        label = {
                            Text(provider.displayName.substringBefore(" ("))
                        },
                        leadingIcon = if (isPromptProvider) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("prompt_provider_${provider.name.lowercase()}"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            val activeTextProvider = promptProvider ?: selectedProvider
            val activeTextModel = when (activeTextProvider) {
                AiProviderType.GEMINI_BYOK -> geminiTextModel
                AiProviderType.OPENAI_BYOK -> openAiTextModel
                AiProviderType.TOGETHER_BYOK -> togetherTextModel
                AiProviderType.XAI_BYOK -> xAiTextModel
                AiProviderType.CUSTOM_BYOK -> customTextModel
            }
            OutlinedTextField(
                value = activeTextModel,
                onValueChange = { newModel ->
                    when (activeTextProvider) {
                        AiProviderType.GEMINI_BYOK -> geminiTextModel = newModel
                        AiProviderType.OPENAI_BYOK -> openAiTextModel = newModel
                        AiProviderType.TOGETHER_BYOK -> togetherTextModel = newModel
                        AiProviderType.XAI_BYOK -> xAiTextModel = newModel
                        AiProviderType.CUSTOM_BYOK -> customTextModel = newModel
                    }
                },
                label = { Text("Text model · ${activeTextProvider.displayName.substringBefore(" (")}") },
                placeholder = { Text(activeTextProvider.defaultTextModel) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("prompt_text_model_input"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (selectedProvider) {
                AiProviderType.GEMINI_BYOK -> {
                    SecretKeyField(
                        label = "Gemini API Key",
                        placeholder = "AIza...",
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        testTag = "gemini_key_input",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ProviderDocsButton(
                        label = selectedProvider.docsLabel ?: "Get API Key",
                        onClick = {
                            selectedProvider.docsUrl?.let { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AiModelSelectorSection(
                        provider = AiProviderType.GEMINI_BYOK,
                        apiKey = geminiKey,
                        customBaseUrl = "",
                        selectedModel = geminiModel,
                        modelInputTag = "gemini_model_input",
                        connectionStatus = activeStatus,
                        onTestAndFetch = {
                            onTestAndFetchModels(AiProviderType.GEMINI_BYOK, geminiKey, "")
                        },
                        onSelectModel = { geminiModel = it },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    ProviderDocsButton(
                        label = selectedProvider.docsLabel ?: "Get API Key",
                        onClick = {
                            selectedProvider.docsUrl?.let { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AiModelSelectorSection(
                        provider = AiProviderType.OPENAI_BYOK,
                        apiKey = openAiKey,
                        customBaseUrl = "",
                        selectedModel = openAiModel,
                        modelInputTag = "openai_model_input",
                        connectionStatus = activeStatus,
                        onTestAndFetch = {
                            onTestAndFetchModels(AiProviderType.OPENAI_BYOK, openAiKey, "")
                        },
                        onSelectModel = { openAiModel = it },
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
                AiProviderType.TOGETHER_BYOK -> {
                    SecretKeyField(
                        label = "Together AI API Key",
                        placeholder = "tgp_v1_...",
                        value = togetherKey,
                        onValueChange = { togetherKey = it },
                        testTag = "together_key_input",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ProviderDocsButton(
                        label = selectedProvider.docsLabel ?: "Get API Key",
                        onClick = {
                            selectedProvider.docsUrl?.let { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AiModelSelectorSection(
                        provider = AiProviderType.TOGETHER_BYOK,
                        apiKey = togetherKey,
                        customBaseUrl = "",
                        selectedModel = togetherModel,
                        modelInputTag = "together_model_input",
                        connectionStatus = activeStatus,
                        onTestAndFetch = {
                            onTestAndFetchModels(AiProviderType.TOGETHER_BYOK, togetherKey, "")
                        },
                        onSelectModel = { togetherModel = it },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Text-to-image and FLUX Kontext photo edits via api.together.ai. Prompt Refine uses your selected text model.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (togetherKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ClearKeyRow(
                            isSaving = isSaving,
                            onClear = {
                                togetherKey = ""
                                onClearKey(AiProviderType.TOGETHER_BYOK)
                            },
                        )
                    }
                }
                AiProviderType.XAI_BYOK -> {
                    SecretKeyField(
                        label = "xAI API Key",
                        placeholder = "xai-...",
                        value = xAiKey,
                        onValueChange = { xAiKey = it },
                        testTag = "xai_key_input",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ProviderDocsButton(
                        label = selectedProvider.docsLabel ?: "Get API Key",
                        onClick = {
                            selectedProvider.docsUrl?.let { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AiModelSelectorSection(
                        provider = AiProviderType.XAI_BYOK,
                        apiKey = xAiKey,
                        customBaseUrl = "",
                        selectedModel = xAiModel,
                        modelInputTag = "xai_model_input",
                        connectionStatus = activeStatus,
                        onTestAndFetch = {
                            onTestAndFetchModels(AiProviderType.XAI_BYOK, xAiKey, "")
                        },
                        onSelectModel = { xAiModel = it },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Text-to-image and image edits via api.x.ai with 1K/2K output. Prompt Refine uses your selected text model.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (xAiKey.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ClearKeyRow(
                            isSaving = isSaving,
                            onClear = {
                                xAiKey = ""
                                onClearKey(AiProviderType.XAI_BYOK)
                            },
                        )
                    }
                }
                AiProviderType.CUSTOM_BYOK -> {
                    Text(
                        text = "SAVED KEY PROFILES",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        customKeys.forEachIndexed { index, key ->
                            val isSelected = key.id == activeCustomKeyId
                            FilterChip(
                                selected = isSelected,
                                onClick = { activeCustomKeyId = key.id },
                                label = {
                                    Text(
                                        text = key.name.ifBlank { "Key ${index + 1}" },
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                } else null,
                            )
                        }
                        AssistChip(
                            onClick = {
                                val newKey = CustomAiKey(
                                    name = "Key ${customKeys.size + 1}",
                                    baseUrl = activeCustomKey.baseUrl,
                                    apiKey = "",
                                    selectedModel = AiProviderType.CUSTOM_BYOK.defaultImageModel,
                                )
                                customKeys = customKeys + newKey
                                activeCustomKeyId = newKey.id
                            },
                            label = { Text("+ Add Key") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = activeCustomKey.name,
                        onValueChange = { newName ->
                            customKeys = customKeys.mapIndexed { i, item ->
                                if (i == activeCustomKeyIndex) item.copy(name = newName) else item
                            }
                        },
                        label = { Text("Profile Name") },
                        placeholder = { Text("e.g. Together FLUX, Local vLLM, DeepInfra") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = activeCustomKey.baseUrl,
                        onValueChange = { newUrl ->
                            customKeys = customKeys.mapIndexed { i, item ->
                                if (i == activeCustomKeyIndex) item.copy(baseUrl = newUrl) else item
                            }
                        },
                        label = { Text("HTTPS Base URL") },
                        placeholder = { Text("https://api.your-provider.com/v1") },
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
                        value = activeCustomKey.apiKey,
                        onValueChange = { newKey ->
                            customKeys = customKeys.mapIndexed { i, item ->
                                if (i == activeCustomKeyIndex) item.copy(apiKey = newKey) else item
                            }
                        },
                        testTag = "custom_key_input",
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AiModelSelectorSection(
                        provider = AiProviderType.CUSTOM_BYOK,
                        apiKey = activeCustomKey.apiKey,
                        customBaseUrl = activeCustomKey.baseUrl,
                        selectedModel = activeCustomKey.selectedModel,
                        modelInputTag = "custom_model_input",
                        connectionStatus = activeStatus,
                        onTestAndFetch = {
                            onTestAndFetchModels(AiProviderType.CUSTOM_BYOK, activeCustomKey.apiKey, activeCustomKey.baseUrl)
                        },
                        onSelectModel = { newModel ->
                            customKeys = customKeys.mapIndexed { i, item ->
                                if (i == activeCustomKeyIndex) item.copy(selectedModel = newModel) else item
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Calls GET {baseUrl}/models, POST {baseUrl}/images/generations, /images/edits for remix, and /chat/completions for prompt refinement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (customKeys.size > 1) {
                        OutlinedButton(
                            onClick = {
                                val remaining = customKeys.filterIndexed { i, _ -> i != activeCustomKeyIndex }
                                customKeys = remaining
                                activeCustomKeyId = remaining.first().id
                            },
                            enabled = !isSaving,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete \"${activeCustomKey.name.ifBlank { "This Key Profile" }}\"")
                        }
                    } else if (activeCustomKey.apiKey.isNotBlank() || activeCustomKey.baseUrl.isNotBlank()) {
                        ClearKeyRow(
                            isSaving = isSaving,
                            onClear = {
                                customKeys = listOf(
                                    CustomAiKey(
                                        id = activeCustomKey.id,
                                        name = "Custom Key 1",
                                        baseUrl = "",
                                        apiKey = "",
                                        selectedModel = AiProviderType.CUSTOM_BYOK.defaultImageModel,
                                    ),
                                )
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
                        .weight(1f),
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
                                togetherApiKey = togetherKey.trim(),
                                togetherModel = togetherModel.trim(),
                                xAiApiKey = xAiKey.trim(),
                                xAiModel = xAiModel.trim(),
                                customKeys = customKeys.map {
                                    it.copy(
                                        name = it.name.trim(),
                                        baseUrl = it.baseUrl.trim(),
                                        apiKey = it.apiKey.trim(),
                                        selectedModel = it.selectedModel.trim(),
                                    )
                                },
                                activeCustomKeyId = activeCustomKeyId,
                                promptProvider = promptProvider,
                                geminiTextModel = geminiTextModel.trim(),
                                openAiTextModel = openAiTextModel.trim(),
                                togetherTextModel = togetherTextModel.trim(),
                                xAiTextModel = xAiTextModel.trim(),
                                customTextModel = customTextModel.trim(),
                            ),
                        )
                        onDismiss()
                    },
                    enabled = !isSaving,
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1.3f)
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
private fun ProviderDocsButton(
    label: String,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        shape = CircleShape,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(label)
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
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                        if (pasted.isNotEmpty()) onValueChange(pasted)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = "Paste API key",
                    )
                }
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (visible) "Hide API key" else "Show API key",
                    )
                }
            }
        },
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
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
