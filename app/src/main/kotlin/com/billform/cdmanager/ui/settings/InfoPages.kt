package com.billform.cdmanager.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 相关信息页的说明子页面（UI-24）。
 *
 * 信息量较大的说明不堆在相关信息页，各自独立成页，由该页提供入口。
 */

/** 说明子页的统一骨架：标题栏 + 可滚动内容。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
            content = content,
        )
    }
}

/** 带小标题的说明卡片。 */
@Composable
private fun InfoCard(title: String, body: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            body()
        }
    }
}

/** 段落文字。 */
@Composable
private fun Paragraph(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 项目符号列表中的一行。 */
@Composable
private fun Bullet(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "·",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 隐私与数据。 */
@Composable
fun PrivacyScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    InfoPageScaffold(title = "隐私与数据", onBack = onBack, modifier = modifier) {
        InfoCard(title = "数据存在哪里") {
            Bullet("存单、设置等数据保存在本机数据库（应用私有目录），默认不会上传到任何地方。")
            Bullet("只有在「设置 → 云同步」配置并执行同步后，数据才会通过 WebDAV 上传到你自己的坚果云账号。")
            Bullet("本应用不提供、也不经过任何中转服务器，开发者无法访问你的数据。")
        }

        InfoCard(title = "凭据保护") {
            Bullet("坚果云应用密码使用 Android 系统密钥库（Keystore）加密后仅存本机。")
            Bullet("界面与代码都不会读取或显示已保存的明文密码。")
        }

        InfoCard(title = "无数据采集") {
            Bullet("不接入任何统计、广告、崩溃上报或消息推送 SDK。")
            Bullet("不申请与功能无关的权限；提醒所需的日历、通知、精确闹钟权限由你自行决定是否授予。")
        }

        InfoCard(title = "数据安全与迁移") {
            Bullet("卸载应用会清空本机数据（含已下载的安装包），云端数据不受影响。")
            Bullet("换机前建议先执行一次「立即同步」，或导出 JSON 备份文件，再在新机恢复。")
            Bullet("导出的 JSON 只包含存单业务字段，不含密码等凭据信息。")
        }
    }
}

/** 提醒说明与免责。 */
@Composable
fun ReminderNoticeScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    InfoPageScaffold(title = "提醒说明与免责", onBack = onBack, modifier = modifier) {
        InfoCard(title = "提醒怎么工作") {
            Bullet("提醒时刻固定为「到期日前 3 天的 08:00」（设备本地时区）。")
            Bullet("同时写入系统日历事件并在本机发出通知，两条通道互为冗余。")
            Bullet("若在提醒时刻之后、到期之前才录入存单，会立即补发一次通知，并在日历中写入到期日当天的提醒。")
            Bullet("存单已过期后不再排提醒，改由启动弹窗汇总处置。")
        }

        InfoCard(title = "可能影响提醒的情况") {
            Bullet("未授予日历权限：只发本地通知，不写日历。")
            Bullet("未授予通知权限：只写日历，不弹通知。")
            Bullet("未授予精确闹钟权限（Android 12 及以上）：提醒时间可能被系统推迟。")
            Bullet("手机的省电 / 后台管理策略可能延迟甚至抑制闹钟与通知；建议把本应用加入电池优化白名单。")
            Bullet("设备重启后提醒会自动恢复，但恢复前仍可能错过极短窗口内的提醒。")
        }

        InfoCard(title = "免责声明") {
            Paragraph("提醒仅为辅助手段，可能因系统策略、权限设置、设备状态等原因延迟或失效。")
            Paragraph("请以银行存单的实际到期日为准，不要仅依赖本应用的提醒。")
            Paragraph("本应用不对因提醒未送达、延迟或数据录入错误造成的任何损失承担责任。")
        }
    }
}

/** 使用帮助。 */
@Composable
fun HelpScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    InfoPageScaffold(title = "使用帮助", onBack = onBack, modifier = modifier) {
        InfoCard(title = "三步上手") {
            Bullet("① 进入「维护 → 新增存单」，填写银行、尾号、户主代号、存入日期与存储年限（到期日期会自动生成，也可手动修改）。")
            Bullet("② 首次进入时按提示授予日历与通知权限，确保提醒能送达。")
            Bullet("③ 之后无需操作，到期日前 3 天会自动提醒。")
        }

        InfoCard(title = "四个页面") {
            Bullet("单据：全部存单的彩色卡片，单页一张、左右滑动，顶部显示「第 x / 共 y 张」。")
            Bullet("临期：只显示已过期与距到期 30 天内的存单，符合条件的有几张就显示几张。")
            Bullet("维护：新增存单，以及现有列表（可修改、删除；删除前会二次确认）。")
            Bullet("设置：提醒权限、提醒日历、数据备份、云同步、相关信息。")
        }

        InfoCard(title = "颜色与标记") {
            Bullet("金黄色：距到期 3 天以内的存单（快到期）。")
            Bullet("红色：已到期的存单。")
            Bullet("卡片置灰并带「已过期」角标：已到期且你选择保留的存单。")
        }

        InfoCard(title = "云同步怎么配") {
            Bullet("在坚果云网页端「账户信息 → 安全选项 → 添加应用密码」生成一个应用密码（不要使用登录密码）。")
            Bullet("在「设置 → 云同步 → 配置云同步」填入服务器地址（默认已填坚果云）、注册邮箱与该应用密码。")
            Bullet("同步为双向合并：两端数据取最后修改较晚者，删除也会同步，不会因为换机而复活旧数据。")
        }

        InfoCard(title = "换机与备份") {
            Bullet("换机：新机安装后配置同样的云同步账号，点「立即同步」即可拉回全部存单。")
            Bullet("也可以「数据备份 → 导出」为 JSON 文件，在新机用「导入」恢复（按唯一键去重）。")
            Bullet("卸载应用会清空本机数据，操作前请确认已同步或已导出。")
        }
    }
}

/** 更新日志。 */
@Composable
fun ChangelogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    InfoPageScaffold(title = "更新日志", onBack = onBack, modifier = modifier) {
        CHANGELOG.forEach { entry ->
            InfoCard(title = "${entry.version}（${entry.date}）") {
                entry.items.forEach { Bullet(it) }
            }
        }
    }
}

/** 一条更新记录。 */
internal data class ChangeEntry(
    val version: String,
    val date: String,
    val items: List<String>,
)

/**
 * 更新日志数据。
 *
 * 发新版时在列表顶部追加一条；版本号与 `app/build.gradle.kts` 的 `appVersionName` 保持一致。
 */
internal val CHANGELOG: List<ChangeEntry> = listOf(
    ChangeEntry(
        version = "1.0.0",
        date = "2026-11-27",
        items = listOf(
            "存单管理：银行、尾号、户主代号、存入日期、存储年限、到期日期",
            "到期提醒：到期日前 3 天 08:00，系统日历 + 本地通知双通道",
            "临期清单：只显示已过期与距到期 30 天内的存单",
            "云同步：坚果云 WebDAV 双向合并，含删除同步，凭据经系统密钥库加密",
            "数据备份：JSON 导出 / 导入，换机可用",
            "检查更新：从云端获取新版安装包并直接安装",
            "提醒日历可选择，「清理残留提醒」可重建未到期存单的日程",
            "快到期用金黄色、已到期用红色强调，维护列表同步着色",
            "「清除配置」增加二次确认，避免误触丢失云端配置",
        ),
    ),
)
