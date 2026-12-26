package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ssh.PendingHostKeyPrompt
import com.example.ssh.PendingPasswordPrompt
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun HostKeyTrustDialog(
    prompt: PendingHostKeyPrompt,
    onDecision: (Boolean) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onDecision(false) },
        icon = {
            Icon(
                imageVector = if (prompt.isKeyChanged) Icons.Default.Warning else Icons.Default.Security,
                contentDescription = null,
                tint = if (prompt.isKeyChanged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (prompt.isKeyChanged) "Peringatan: Kunci Host Berubah!" else "Verifikasi Kunci Host SSH",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (prompt.isKeyChanged) {
                        "Fingerprint untuk ${prompt.hostname}:${prompt.port} berbeda dari yang tersimpan di Known Hosts. Pastikan server baru saja diinstal ulang atau periksa kemungkinan MITM."
                    } else {
                        "Keaslian host ${prompt.hostname}:${prompt.port} belum dikenal. Apakah Anda ingin mempercayai dan menyimpannya ke Known Hosts?"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Algoritma: ${prompt.algorithm}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = prompt.fingerprint,
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDecision(true) },
                modifier = Modifier.testTag("trust_host_key_button"),
                colors = if (prompt.isKeyChanged) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text("Percayai Kunci")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { onDecision(false) },
                modifier = Modifier.testTag("reject_host_key_button")
            ) {
                Text("Tolak")
            }
        }
    )
}

@Composable
fun InteractivePasswordDialog(
    prompt: PendingPasswordPrompt,
    onSubmit: (String?) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onSubmit(null) },
        title = { Text("Autentikasi SSH", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(prompt.promptText, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Tampilkan password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("interactive_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(password) },
                modifier = Modifier.testTag("interactive_password_submit")
            ) {
                Text("Masuk")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = { onSubmit(null) }) {
                Text("Batal")
            }
        }
    )
}
