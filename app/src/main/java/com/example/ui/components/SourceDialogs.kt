package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun ChangeSourceDialog(
    isChecking: Boolean,
    error: String?,
    onSubmit: (address: String) -> Unit,
    onDismiss: () -> Unit
) {
    var address by rememberSaveable { mutableStateOf("") }
    val canSubmit = address.isNotBlank() && !isChecking

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đổi nguồn") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Nhập tên miền mới của trang. Chỉ nhập địa chỉ bạn tin tưởng.")
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Tên miền") },
                    placeholder = { Text("hoathinh3d.si") },
                    singleLine = true,
                    enabled = !isChecking,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSubmit) onSubmit(address) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("source_address_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(address) },
                enabled = canSubmit,
                modifier = Modifier.testTag("source_address_submit")
            ) {
                if (isChecking) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("Dùng nguồn này")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
fun ReloginDialog(
    host: String,
    username: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Đăng nhập lại?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gửi mật khẩu đã lưu của $username tới:")
                Text(
                    host,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("relogin_host")
                )
                Text("Kiểm tra kỹ tên miền. Nếu gõ nhầm, chọn Để sau.")
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, modifier = Modifier.testTag("relogin_confirm")) { Text("Đăng nhập lại") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Để sau") } }
    )
}
