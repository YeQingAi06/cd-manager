package com.billform.cdmanager.ui.maintain

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.billform.cdmanager.domain.model.BankPreset
import com.billform.cdmanager.domain.model.TermPreset
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** 新增 / 修改存单表单页（UI-10 / UI-13）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificateFormScreen(
    viewModel: CertificateFormViewModel,
    onFinished: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = viewModel.state

    LaunchedEffect(state.saved) {
        if (state.saved) onFinished()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "修改存单" else "新增存单") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BankField(
                value = state.bankName,
                onValueChange = viewModel::onBankNameChange,
                error = state.errorField == FormField.BANK,
            )

            OutlinedTextField(
                value = state.tailNumber,
                onValueChange = viewModel::onTailNumberChange,
                label = { Text("存单尾号（1-4 位数字）") },
                singleLine = true,
                isError = state.errorField == FormField.TAIL_NUMBER,
                supportingText = errorSupport(state.errorField == FormField.TAIL_NUMBER, state.errorMessage),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.ownerCode,
                onValueChange = viewModel::onOwnerCodeChange,
                label = { Text("户主代号") },
                singleLine = true,
                isError = state.errorField == FormField.OWNER_CODE,
                supportingText = errorSupport(state.errorField == FormField.OWNER_CODE, state.errorMessage),
                modifier = Modifier.fillMaxWidth(),
            )

            DateField(
                label = "存入日期",
                value = state.depositDate,
                onValueChange = viewModel::onDepositDateChange,
            )

            TermYearsField(
                value = state.termYears,
                onValueChange = viewModel::onTermYearsChange,
                error = state.errorField == FormField.TERM_YEARS,
                errorMessage = state.errorMessage,
            )

            DateField(
                label = if (state.autoRenew) {
                    "首次到期日期（自动转存按存入日期＋年限循环推算）"
                } else {
                    "到期日期（填存入日期与存储年限后自动生成，可修改）"
                },
                value = state.maturityDate,
                onValueChange = viewModel::onMaturityDateChange,
                isError = state.errorField == FormField.MATURITY_DATE,
                supporting = errorSupport(state.errorField == FormField.MATURITY_DATE, state.errorMessage),
            )

            AutoRenewField(
                checked = state.autoRenew,
                onCheckedChange = viewModel::onAutoRenewChange,
            )

            if (state.errorField == FormField.GENERAL && state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = viewModel::submit,
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("保存")
            }
        }
    }
}

@Composable
private fun BankField(
    value: String,
    onValueChange: (String) -> Unit,
    error: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("单据银行（可选择或手动输入）") },
            singleLine = true,
            isError = error,
            supportingText = errorSupport(error, "请填写银行名称"),
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "选择银行")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            BankPreset.names.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        onValueChange(name)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** 自动转存开关：到期后自动续存，无需人工处置。 */
@Composable
private fun AutoRenewField(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("自动转存", style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "到期后自动转存，按新到期日计算；到期 30 天内显示过期天数",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** 存储年限输入：下拉 1/2/3/5 年，也支持手工输入整年（UI-19）。 */
@Composable
private fun TermYearsField(
    value: String,
    onValueChange: (String) -> Unit,
    error: Boolean,
    errorMessage: String?,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("存储年限（年，可选择或手动输入）") },
            singleLine = true,
            isError = error,
            supportingText = errorSupport(error, errorMessage),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            trailingIcon = {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Default.ArrowDropDown, contentDescription = "选择存储年限")
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TermPreset.years.forEach { years ->
                DropdownMenuItem(
                    text = { Text("$years 年") },
                    onClick = {
                        onValueChange(years.toString())
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    value: LocalDate?,
    onValueChange: (LocalDate) -> Unit,
    isError: Boolean = false,
    supporting: @Composable (() -> Unit)? = null,
) {
    var showPicker by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value?.toString().orEmpty(),
            onValueChange = { },
            readOnly = true,
            label = { Text(label) },
            singleLine = true,
            isError = isError,
            supportingText = supporting,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { showPicker = true }) {
            Icon(Icons.Default.DateRange, contentDescription = "选择$label")
        }
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = value
                ?.atStartOfDay(ZoneOffset.UTC)
                ?.toInstant()
                ?.toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onValueChange(
                                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            )
                        }
                        showPicker = false
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun errorSupport(visible: Boolean, message: String?): (@Composable () -> Unit)? {
    if (!visible || message == null) return null
    return {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Normal,
        )
    }
}
