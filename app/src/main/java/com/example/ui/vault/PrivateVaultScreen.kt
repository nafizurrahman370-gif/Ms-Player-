package com.example.ui.vault

import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.VaultLockType
import com.example.util.FormatUtils
import com.example.viewmodel.MSPlayerViewModel

@Composable
fun PrivateVaultScreen(
    viewModel: MSPlayerViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()

    BackHandler { onClose() }

    val isConfigured = prefs.vaultSecretHash.isNotEmpty()

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("vault_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close Vault")
                }
                Icon(
                    imageVector = if (isUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Private Vault", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (isUnlocked) "${vaultItems.size} hidden videos • Isolated storage" else "Protected Privacy Folder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when {
                !isConfigured -> {
                    VaultSetupSection(
                        initialQuestion = prefs.vaultSecurityQuestion,
                        onSave = { type, secret, question, answer, biometric ->
                            viewModel.configureVaultLock(type, secret, question, answer, biometric)
                        }
                    )
                }
                !isUnlocked -> {
                    VaultUnlockSection(
                        lockType = prefs.vaultLockType,
                        securityQuestion = prefs.vaultSecurityQuestion,
                        biometricEnabled = prefs.vaultBiometricEnabled,
                        onVerifySecret = { viewModel.verifyVaultSecret(it) },
                        onVerifyRecovery = { viewModel.verifyVaultSecurityAnswer(it) },
                        onResetLock = { newPin ->
                            viewModel.configureVaultLock(
                                VaultLockType.PIN,
                                newPin,
                                prefs.vaultSecurityQuestion,
                                "",
                                prefs.vaultBiometricEnabled
                            )
                        },
                        onBiometricSuccess = { viewModel.unlockVault() },
                        onBiometricRequest = {
                            triggerBiometricAuth(
                                activity = context as? FragmentActivity,
                                onSuccess = { viewModel.unlockVault() },
                                onError = { viewModel.emitMessage(it) }
                            )
                        }
                    )
                }
                else -> {
                    // Unlocked Private Vault Gallery
                    if (vaultItems.isEmpty()) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Security,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(16.dp))
                                Text("Private Vault is Empty", style = MaterialTheme.typography.titleLarge)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "Long-press any video in your Video Library or tap its 3-dot menu -> \"Hide in Private Vault\" to isolate it with .nomedia protection.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(vaultItems, key = { it.id }) { item ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.playVaultVideo(item) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Filled.PlayArrow,
                                                    contentDescription = "Play private video",
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.originalTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${FormatUtils.formatDuration(item.durationMs)} • ${FormatUtils.formatFileSize(item.sizeBytes)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { viewModel.restoreFromVault(item) }) {
                                            Icon(Icons.Filled.Visibility, contentDescription = "Unhide video")
                                        }
                                        IconButton(onClick = { viewModel.deleteVaultItem(item) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete permanently")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultSetupSection(
    initialQuestion: String,
    onSave: (VaultLockType, String, String, String, Boolean) -> Unit
) {
    var selectedType by remember { mutableStateOf(VaultLockType.PIN) }
    var secret by remember { mutableStateOf("") }
    var patternNodes by remember { mutableStateOf<List<Int>>(emptyList()) }
    var question by remember { mutableStateOf(initialQuestion) }
    var answer by remember { mutableStateOf("") }
    var biometric by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Set Up Privacy Folder Lock", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Protect hidden videos with a PIN, 3x3 Pattern, Password, Biometric Unlock, and a recovery security question.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VaultLockType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = {
                            selectedType = type
                            secret = ""
                            patternNodes = emptyList()
                            errorText = null
                        },
                        label = { Text(type.name) }
                    )
                }
            }
        }
        item {
            if (selectedType == VaultLockType.PATTERN) {
                PatternGridInput(
                    selectedNodes = patternNodes,
                    onNodeClick = { node ->
                        if (node !in patternNodes) patternNodes = patternNodes + node
                    },
                    onClear = { patternNodes = emptyList() }
                )
            } else {
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text(if (selectedType == VaultLockType.PIN) "Enter 4-6 Digit PIN" else "Enter Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_setup_secret_input")
                )
            }
        }
        item {
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Recovery Security Question") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = answer,
                onValueChange = { answer = it },
                label = { Text("Recovery Answer") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_setup_answer_input")
            )
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Enable Biometric / Fingerprint Unlock", modifier = Modifier.weight(1f))
                Switch(checked = biometric, onCheckedChange = { biometric = it })
            }
        }
        errorText?.let { err ->
            item {
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            Button(
                onClick = {
                    val effectiveSecret = if (selectedType == VaultLockType.PATTERN) {
                        patternNodes.joinToString("-")
                    } else secret.trim()

                    when {
                        selectedType == VaultLockType.PIN && effectiveSecret.length < 4 ->
                            errorText = "PIN must be at least 4 digits."
                        selectedType == VaultLockType.PATTERN && patternNodes.size < 4 ->
                            errorText = "Tap at least 4 dots for your pattern."
                        effectiveSecret.length < 4 ->
                            errorText = "Password must be at least 4 characters."
                        answer.isBlank() ->
                            errorText = "Provide a recovery security answer."
                        else -> {
                            errorText = null
                            onSave(selectedType, effectiveSecret, question, answer, biometric)
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_save_lock_button")
            ) {
                Text("Create Protected Vault")
            }
        }
    }
}

@Composable
private fun VaultUnlockSection(
    lockType: VaultLockType,
    securityQuestion: String,
    biometricEnabled: Boolean,
    onVerifySecret: (String) -> Boolean,
    onVerifyRecovery: (String) -> Boolean,
    onResetLock: (String) -> Unit,
    onBiometricSuccess: () -> Unit,
    onBiometricRequest: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    var patternNodes by remember { mutableStateOf<List<Int>>(emptyList()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var recoveryAnswer by remember { mutableStateOf("") }
    var newPinDraft by remember { mutableStateOf("") }
    var recoveryVerified by remember { mutableStateOf(false) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Unlock Private Vault", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            "Verify your ${lockType.label}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        if (lockType == VaultLockType.PATTERN) {
            PatternGridInput(
                selectedNodes = patternNodes,
                onNodeClick = { node -> if (node !in patternNodes) patternNodes = patternNodes + node },
                onClear = { patternNodes = emptyList() }
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val ok = onVerifySecret(patternNodes.joinToString("-"))
                    if (!ok) {
                        errorMsg = "Incorrect pattern"
                        patternNodes = emptyList()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Unlock with Pattern") }
        } else {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    errorMsg = null
                },
                label = { Text(if (lockType == VaultLockType.PIN) "PIN" else "Password") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_unlock_input")
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    if (!onVerifySecret(input)) {
                        errorMsg = "Incorrect credentials"
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_unlock_button")
            ) { Text("Unlock Vault") }
        }

        errorMsg?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        if (biometricEnabled) {
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onBiometricRequest,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Fingerprint, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Unlock with Biometrics")
            }
        }

        Spacer(Modifier.height(10.dp))
        TextButton(onClick = { showRecoveryDialog = true }) {
            Text("Forgot PIN / Pattern? Use Security Question")
        }
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            title = { Text("Vault Recovery") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(securityQuestion, style = MaterialTheme.typography.titleSmall)
                    if (!recoveryVerified) {
                        OutlinedTextField(
                            value = recoveryAnswer,
                            onValueChange = { recoveryAnswer = it },
                            label = { Text("Your Answer") },
                            singleLine = true
                        )
                    } else {
                        OutlinedTextField(
                            value = newPinDraft,
                            onValueChange = { newPinDraft = it },
                            label = { Text("New 4-Digit PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (!recoveryVerified) {
                        if (onVerifyRecovery(recoveryAnswer)) {
                            recoveryVerified = true
                        }
                    } else if (newPinDraft.length >= 4) {
                        onResetLock(newPinDraft)
                        showRecoveryDialog = false
                    }
                }) {
                    Text(if (!recoveryVerified) "Verify" else "Reset & Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PatternGridInput(
    selectedNodes: List<Int>,
    onNodeClick: (Int) -> Unit,
    onClear: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        for (row in 0..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                for (col in 0..2) {
                    val idx = row * 3 + col + 1
                    val order = selectedNodes.indexOf(idx)
                    val isSelected = order >= 0
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .border(
                                width = 2.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                            .clickable { onNodeClick(idx) }
                    ) {
                        Text(
                            text = if (isSelected) "${order + 1}" else "•",
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        if (selectedNodes.isNotEmpty()) {
            TextButton(onClick = onClear) { Text("Clear Pattern (${selectedNodes.size} dots)") }
        }
    }
}

private fun triggerBiometricAuth(
    activity: FragmentActivity?,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    if (activity == null) {
        onError("Biometric prompt requires a FragmentActivity host")
        return
    }
    val manager = BiometricManager.from(activity)
    val canAuth = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
        onError("No biometric or device lock enrolled on this device")
        return
    }
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onError(errString.toString())
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock MS Player Vault")
        .setSubtitle("Authenticate to access hidden videos")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        .build()
    prompt.authenticate(info)
}
