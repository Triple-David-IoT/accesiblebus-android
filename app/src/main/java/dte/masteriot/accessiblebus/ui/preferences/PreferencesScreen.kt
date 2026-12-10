
package dte.masteriot.accessiblebus.ui.preferences

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import dte.masteriot.accessiblebus.R
import dte.masteriot.accessiblebus.core.config.AppConfig
import dte.masteriot.accessiblebus.core.config.AppConfigDefaults
import dte.masteriot.accessiblebus.core.config.ConnectionAddress
import dte.masteriot.accessiblebus.core.config.ConnectionProfile
import dte.masteriot.accessiblebus.core.config.AppConfigRepository
import dte.masteriot.accessiblebus.core.config.AppLanguage
import kotlinx.coroutines.launch

@Composable
fun PreferencesScreen(
    profile: ConnectionProfile,
    repository: AppConfigRepository,
    onBack: () -> Unit,
    onTestVoice: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    val preferencesViewModel: PreferencesViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>
            ): T {
                return PreferencesViewModel(repository) as T
            }
        }
    )

    val preferencesUiState by preferencesViewModel.uiState
        .collectAsState()

    val accessibilityPreferences =
        preferencesUiState.accessibilityPreferences

    val landscape =
        LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val voiceMode = accessibilityPreferences.voiceMode
    val vibrationEnabled = accessibilityPreferences.vibrationEnabled
    val highContrastEnabled = accessibilityPreferences.highContrastEnabled

    var selectedLanguage by remember(accessibilityPreferences.language) {
        mutableStateOf(accessibilityPreferences.language)
    }

    // Environment being edited.
    var selectedProfile by remember(profile) {
        mutableStateOf(profile)
    }

    // Environment that was active when Preferences was opened.
    val initialProfile = remember(profile) {
        profile
    }

    val configFlow = remember(selectedProfile) {
        repository.config(selectedProfile)
    }

    val config by configFlow.collectAsState(
        initial = when (selectedProfile) {
            ConnectionProfile.LABORATORY ->
                AppConfigDefaults.laboratory

            ConnectionProfile.COURSE ->
                AppConfigDefaults.course
        }
    )

    // Connection fields.
    var apiUrl by remember {
        mutableStateOf("")
    }

    var mqttHost by remember {
        mutableStateOf("")
    }

    var mqttPort by remember {
        mutableStateOf("1883")
    }

    var portError by remember {
        mutableStateOf(false)
    }

    // A bare IP is enough; these flag what is not an address at all (ConnectionAddress).
    var apiUrlError by remember {
        mutableStateOf(false)
    }

    var mqttHostError by remember {
        mutableStateOf(false)
    }

    // Update connection fields when the environment changes.
    LaunchedEffect(config) {
        apiUrl = config.apiUrl
        mqttHost = config.mqttHost
        mqttPort = config.mqttPort.toString()

        portError = false
        apiUrlError = false
        mqttHostError = false
    }

    // The connection is read when the app starts (AppContainer).
    val connectionChanged = selectedProfile != initialProfile ||
        apiUrl != config.apiUrl || mqttHost != config.mqttHost || mqttPort != config.mqttPort.toString()

    val savePreferences: () -> Unit = {
        val port = mqttPort.toIntOrNull()
        // Saved in full ("http://192.168.137.1:8000/"), so the user sees what the app will use.
        val normalizedApiUrl = ConnectionAddress.apiBaseUrl(apiUrl)
        apiUrlError = apiUrl.isNotBlank() && normalizedApiUrl == null
        mqttHostError = mqttHost.isNotBlank() &&
            ConnectionAddress.mqttBroker(mqttHost, port ?: ConnectionAddress.MQTT_PORT, null) == null

        if (port != null && port in 1..65535 && !apiUrlError && !mqttHostError) {
            val updatedConfig = AppConfig(
                profile = selectedProfile,
                apiUrl = normalizedApiUrl ?: "",
                mqttHost = mqttHost.trim(),
                mqttPort = port,
                token = config.token,
                voiceMode = voiceMode,
                vibrationEnabled = vibrationEnabled,
                highContrastEnabled = highContrastEnabled
            )

            coroutineScope.launch {
                // Accessibility first: saving the connection makes the DataStore emit again, and
                // that would replace the choices on screen (language included) before they are saved.
                preferencesViewModel.saveAccessibilityPreferences()

                repository.saveConfig(updatedConfig)

                repository.saveActiveProfile(selectedProfile)

                onBack()
            }
        } else {
            portError = true
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .heightIn(min = 56.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.preferences_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Normal
            )

            // ---------------------------------------------------------
            // NOTIFICATIONS
            // ---------------------------------------------------------

            PreferencesSectionTitle(
                title = stringResource(R.string.preferences_notifications)
            )

            Text(
                text = stringResource(R.string.preferences_voice),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            VoiceModeSelector(
                selectedMode = voiceMode,
                onModeSelected = { mode ->
                    preferencesViewModel.updateVoiceMode(mode)
                }
            )

            VoiceModeDescription(
                mode = voiceMode
            )

            // Vibration.
            PreferenceSwitchRow(
                title = stringResource(R.string.preferences_vibration),
                description = stringResource(R.string.preferences_vibration_description),
                checked = vibrationEnabled,
                onCheckedChange = { enabled ->
                    preferencesViewModel.updateVibration(enabled)
                }
            )

            // High contrast.
            PreferenceSwitchRow(
                title = stringResource(R.string.preferences_high_contrast),
                description = stringResource(R.string.preferences_high_contrast_description),
                checked = highContrastEnabled,
                onCheckedChange = { enabled ->
                    preferencesViewModel.updateHighContrast(enabled)
                }
            )

            PreferencesSectionTitle(
                title = stringResource(R.string.preferences_language)
            )

            LanguageSelector(
                selectedLanguage = selectedLanguage,
                onLanguageSelected = {
                    selectedLanguage = it
                    preferencesViewModel.updateLanguage(it)
                }
            )

            // Test voice.
            TestVoiceButton(
                onClick = onTestVoice,
                modifier = Modifier.fillMaxWidth()
            )

            // ---------------------------------------------------------
            // CONNECTION
            // ---------------------------------------------------------

            Spacer(
                modifier = Modifier.height(4.dp)
            )

            PreferencesSectionTitle(
                title = stringResource(R.string.preferences_connection)
            )

            // Laboratory / Course selector.
            ConnectionProfileSelector(
                selectedProfile = selectedProfile,
                onProfileSelected = { newProfile ->
                    selectedProfile = newProfile
                }
            )

            // API URL.
            ConnectionTextField(
                value = apiUrl,
                onValueChange = {
                    apiUrl = it
                    apiUrlError = false
                },
                label = stringResource(R.string.preferences_api_url),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri
                ),
                isError = apiUrlError,
                supportingText = if (apiUrlError) {
                    stringResource(R.string.preferences_invalid_address)
                } else {
                    stringResource(R.string.preferences_api_url_hint)
                }
            )

            // Host and port.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConnectionTextField(
                    value = mqttHost,
                    onValueChange = {
                        mqttHost = it
                        mqttHostError = false
                    },
                    label = stringResource(R.string.preferences_broker_host),
                    modifier = Modifier.weight(1.5f),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri
                    ),
                    isError = mqttHostError,
                    supportingText = if (mqttHostError) {
                        stringResource(R.string.preferences_invalid_address)
                    } else {
                        null
                    }
                )

                ConnectionTextField(
                    value = mqttPort,
                    onValueChange = {
                        mqttPort = it

                        val port = it.toIntOrNull()

                        portError = it.isNotBlank() &&
                                (port == null || port !in 1..65535)
                    },
                    label = stringResource(R.string.preferences_port),
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    isError = portError,
                    supportingText = if (portError) {
                        stringResource(R.string.preferences_invalid_port)
                    } else {
                        null
                    }
                )
            }

            // Restart notice.
            if (connectionChanged) {
                ConnectionRestartNotice()
            }

            // Actions.
            PreferencesActionButtons(
                onSave = savePreferences,
                onBack = onBack,
                saveEnabled = !portError && preferencesUiState.isLoaded,
                landscape = landscape
            )

            Spacer(
                modifier = Modifier.height(12.dp)
            )
        }
    }
}
