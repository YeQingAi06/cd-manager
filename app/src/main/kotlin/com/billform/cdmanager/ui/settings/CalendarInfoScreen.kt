package com.billform.cdmanager.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.billform.cdmanager.domain.model.CalendarOption
import com.billform.cdmanager.domain.model.DomainException
import com.billform.cdmanager.domain.port.ReminderCalendarGateway
import com.billform.cdmanager.domain.usecase.RepairRemindersUseCase
import kotlinx.coroutines.launch

/**
 * 日历信息子页的 ViewModel（R33 / R34 / UI-18 / UI-27）。
 *
 * 与原设置页的云同步/备份逻辑解耦，仅负责「提醒日历选择」与「清理残留提醒」。
 */
class CalendarInfoViewModel(
    private val gateway: ReminderCalendarGateway,
    private val repairReminders: RepairRemindersUseCase,
) : ViewModel() {

    var calendars: List<CalendarOption> by mutableStateOf(emptyList())
        private set

    var selectedCalendarId: Long? by mutableStateOf(null)
        private set

    var busy: Boolean by mutableStateOf(false)
        private set

    var message: String? by mutableStateOf(null)
        private set

    /** 读取可写日历与当前选择；无日历权限时列表为空。 */
    fun refresh() {
        viewModelScope.launch {
            runCatching {
                gateway.listWritableCalendars() to gateway.selectedCalendarId()
            }.onSuccess { (available, selected) ->
                calendars = available
                selectedCalendarId = selected
            }
        }
    }

    /** 切换提醒写入的日历；切换后按 R32 重建提醒，使既有事件迁移到新日历。 */
    fun select(calendarId: Long?) {
        viewModelScope.launch {
            runCatching {
                gateway.selectCalendar(calendarId)
                selectedCalendarId = calendarId
                repairReminders()
            }.onSuccess { result ->
                message = "已切换提醒日历，重建 ${result.rebuiltReminders} 条提醒"
            }.onFailure { message = "切换失败：${it.domainMessage()}" }
        }
    }

    /** 清理无对应存单的残留日历事件，并按当前规则重建提醒。 */
    fun repair() {
        if (busy) return
        viewModelScope.launch {
            busy = true
            runCatching { repairReminders() }
                .onSuccess {
                    message = "已清理 ${it.cleanedEvents} 条残留日程，重建 ${it.rebuiltReminders} 条提醒"
                }
                .onFailure { message = "操作失败：${it.domainMessage()}" }
            busy = false
        }
    }

    private fun Throwable.domainMessage(): String =
        if (this is DomainException) errorCode.message else message.orEmpty()
}

/** 日历信息子页：提醒日历选择与残留提醒清理（UI-18 / UI-27）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarInfoScreen(
    viewModel: CalendarInfoViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var showCalendarDialog by remember { mutableStateOf(false) }

    // 进入页面与从系统设置返回后重新读取日历列表（R33）
    LaunchedEffect(Unit) { viewModel.refresh() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("日历信息") },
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text("提醒日历") },
                    supportingContent = { Text("到期提醒写入的系统日历；默认自动选择可写日历") },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = selectedCalendarLabel(viewModel.calendars, viewModel.selectedCalendarId),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showCalendarDialog = true }) { Text("选择") }
                }
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text("清理残留提醒") },
                    supportingContent = { Text("删除无对应存单的日历事件，并按当前规则重建未到期存单的提醒") },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.repair() },
                        enabled = !viewModel.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (viewModel.busy) "处理中…" else "清理残留提醒") }
                }
            }

            viewModel.message?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }

    if (showCalendarDialog) {
        ReminderCalendarDialog(
            calendars = viewModel.calendars,
            selectedCalendarId = viewModel.selectedCalendarId,
            onDismiss = { showCalendarDialog = false },
            onSelect = { calendarId ->
                viewModel.select(calendarId)
                showCalendarDialog = false
            },
        )
    }
}

/** 当前提醒日历的展示文案（未指定时为自动选择）。 */
private fun selectedCalendarLabel(calendars: List<CalendarOption>, selectedId: Long?): String {
    if (selectedId == null) return "自动选择可写日历"
    val current = calendars.firstOrNull { it.id == selectedId }
    return current?.label ?: "已选日历不可用（ID $selectedId）"
}

/** 提醒日历选择对话框（UI-18）。 */
@Composable
private fun ReminderCalendarDialog(
    calendars: List<CalendarOption>,
    selectedCalendarId: Long?,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("提醒日历") },
        text = {
            Column {
                if (calendars.isEmpty()) {
                    Text("未获取到可写日历，请先在「提醒权限」中授予日历权限。")
                } else {
                    CalendarRadioRow(
                        label = "自动选择可写日历",
                        selected = selectedCalendarId == null,
                        onClick = { onSelect(null) },
                    )
                    calendars.forEach { option ->
                        CalendarRadioRow(
                            label = option.label,
                            selected = selectedCalendarId == option.id,
                            onClick = { onSelect(option.id) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}

@Composable
private fun CalendarRadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
