# 存单管家 · CD Manager

> 一款登记银行定期存单、到期前提醒、支持自动转存推算与 WebDAV 跨设备云同步的 Android 应用。
> An Android app to register bank certificates of deposit, remind you before maturity, compute auto-renew rollovers, and sync data across devices via WebDAV.

---

- [中文说明](#中文说明)
- [English](#english)

---

## 中文说明

### 功能特性

- **存单登记**：记录银行、存单尾号（4 位）、户主代号、存入日期、到期日期、存储年限；银行与年限提供预设项，也可手工输入。
- **到期提醒**：到期日前 3 天 08:00 通过「系统日历事件 + 本地精确闹钟通知」双通道提醒，避免单一通道被系统省电策略抑制。
- **自动转存**：开启「自动转存」后，存单到期超过 30 天自动按存入日期 + 年限循环推算新的到期日，并显示已转存次数；转存存单始终保持有效，不会进入到期处置流程。
- **临期清单**：汇总已过期与距到期 30 天内的全部存单，按到期日升序排列，不限条数。
- **启动提醒**：每次冷启动时汇总弹出——已到期未处置的存单逐条询问「删除 / 保留」，快到期存单（剩余 1–3 天）仅作提示。
- **状态高亮**：快到期用金黄色、已到期用红色醒目标识。
- **云同步**：通过 WebDAV（兼容坚果云等）把存单与删除墓碑在多设备间双向合并，冲突取最后动作时间较晚者；同步失败不修改本地数据。
- **备份与恢复**：手动导出 / 导入 JSON 备份文件（仅含存单）。
- **检查更新**：从云端 `cdmanager/apk-release/` 目录列出安装包文件名，解析版本号与本机比较，确认后下载并拉起系统安装界面。

### 自动转存规则

以存单的首次到期日为锚点，每经过一个存期年限推进一个周期：

- 到期后 **30 天（含）以内**：仍显示当前周期，卡片标注「已过期 N 天」（红色）。
- 到期后 **超过 30 天**：自动转存次数 +1，到期日推进到下一周期，不再显示过期。
- 自动转存存单始终为「有效」状态，不触发到期删除 / 保留询问。
- 示例：2020-10-01 存入、3 年期、自动转存 → 2026-09-30 显示「已转存 1 次，还有 1 天到期」；2026-10-02 显示「已转存 1 次，过期 1 天」；2026-11-01 起显示「已转存 2 次，剩 2 年余到期」。

### 云同步配置

1. 设置 → 云同步，填写 WebDAV 服务器地址、账号与应用密码。
2. 密码经 **Android Keystore AES/GCM** 加密后存于本机，应用私钥不可导出，对外只暴露配置摘要。
3. 点击「立即同步」，或在每次冷启动时自动执行（未配置则静默跳过）。
4. 提醒日历选择为**本机设置**，不参与云同步（不同设备的日历 ID 可能不同）。

> 同步与备份使用两份独立文档：备份 `schemaVersion = 2`（仅存单，快照式覆盖恢复）；同步 `schemaVersion = 4`（存单 + 删除墓碑，逐条合并）。新增字段为兼容变更，旧版本文档可正常读取。

### 构建与运行

- 环境：Android Studio（或 JDK 17 + Android SDK），Gradle 8.x。
- 最低支持 Android 8.0（`minSdk = 26`），目标 SDK 35。
- 构建 APK：

  ```bash
  ./gradlew outputArtifacts     # 产出 output/cdmanager-debug-<版本>.apk 与 cdmanager-release-<版本>.apk
  ```

- release 签名凭据存于工程根目录的 `keystore.properties`（含明文密码，**已在 `.gitignore` 中忽略，切勿提交**）。

### 项目结构

采用整洁架构（Clean Architecture），按 Gradle 模块划分边界：

```
:app      — Compose UI · ViewModel · 导航 · 权限申请 · 手动 DI 装配（AppContainer）
:data     — Room · DataStore · 日历/通知适配器 · JSON 备份 · WebDAV 同步/更新
:domain   — 纯 Kotlin 模型 · 用例 · 端口接口 · 领域策略（不依赖 Android）
```

依赖方向恒为 `:app → :domain`、`:app → :data`、`:data → :domain`，不存在反向依赖。`:domain` 为纯 Kotlin 模块，可在 JVM 上直接运行单元测试；架构守护测试 (`ArchitectureGuardTest`) 强制 `:app` 仅能在 `AppContainer.kt` 中引用 `:data` 实现。

### 隐私与安全

- 所有存单数据仅存于本机 Room 数据库，应用**不收集、不上传**任何数据到自有服务器。
- WebDAV 凭据使用 Android Keystore 加密落盘，密钥不出系统安全区。
- 云同步与更新检查只连接用户自行配置的 WebDAV 服务器；未配置时不发起任何网络请求。
- 反馈邮箱为占位符，可在 [AboutScreen.kt](app/src/main/kotlin/com/billform/cdmanager/ui/settings/AboutScreen.kt) 中替换为真实邮箱。

### License

MIT

---

## English

### Features

- **Certificate registration**: record bank name, last-4 digits of the certificate, owner code, deposit date, maturity date, and term in years; presets are provided for banks and terms, with free-form input also supported.
- **Maturity reminders**: a dual-channel reminder (system calendar event + precise local alarm notification) fires at 08:00 three days before maturity, so neither channel being suppressed by battery optimization causes a miss.
- **Auto-renew rollover**: when "auto-renew" is enabled, a certificate that is overdue by more than 30 days automatically advances to the next cycle (deposit date + term years) and shows the rollover count; auto-renew certificates stay active and never enter the maturity disposal flow.
- **Upcoming list**: all expired certificates and those within 30 days of maturity, sorted ascending by maturity date with no count limit.
- **Startup prompt**: on every cold start, a summary dialog asks "delete / retain" for each unhandled matured certificate, and merely notifies about certificates nearing maturity (1–3 days left).
- **Urgency highlighting**: amber for nearing maturity, red for matured/overdue.
- **Cloud sync**: bidirectional merge of certificates and delete tombstones across devices via WebDAV (compatible with Jianguoyun and others); conflicts resolve to the side with the later last-action time, and a failed sync never modifies local data.
- **Backup & restore**: manual export/import of a JSON backup (certificates only).
- **Update check**: lists APK file names in the cloud `cdmanager/apk-release/` directory, parses the version, compares with the installed version, and downloads + launches the system installer on confirmation.

### Auto-renew rollover rules

Anchored at the certificate's first maturity date, each cycle advances by one term:

- Within **30 days (inclusive)** after maturity: the current cycle is still shown, and the card is labeled "overdue N days" (red).
- **More than 30 days** overdue: the rollover count increments by 1, the maturity date advances to the next cycle, and the overdue state is cleared.
- Auto-renew certificates are always "active" and never trigger the delete/retain prompt.
- Example: deposited 2020-10-01, 3-year term, auto-renew → on 2026-09-30 shows "rolled over 1 time, 1 day left"; on 2026-10-02 shows "rolled over 1 time, overdue 1 day"; from 2026-11-01 shows "rolled over 2 times, ~2 years left".

### Cloud sync setup

1. Settings → Cloud Sync, fill in the WebDAV server URL, account, and app password.
2. The password is encrypted with **Android Keystore AES/GCM** and stored locally; the private key is non-exportable, and only a configuration summary (no password) is exposed.
3. Tap "Sync now", or let it run automatically on every cold start (silently skipped when unconfigured).
4. The reminder calendar selection is a **device-local setting** and is not synced (calendar IDs differ across devices).

> Sync and backup use two separate documents: backup `schemaVersion = 2` (certificates only, snapshot overwrite/restore); sync `schemaVersion = 4` (certificates + delete tombstones, per-entry merge). New fields are backward-compatible, so older documents still read correctly.

### Build & run

- Requirements: Android Studio (or JDK 17 + Android SDK), Gradle 8.x.
- Supports Android 8.0+ (`minSdk = 26`), target SDK 35.
- Build APKs:

  ```bash
  ./gradlew outputArtifacts     # produces output/cdmanager-debug-<version>.apk and cdmanager-release-<version>.apk
  ```

- Release signing credentials live in `keystore.properties` at the project root (contains plaintext passwords, **ignored by `.gitignore` — never commit it**).

### Project structure

Clean Architecture with Gradle module boundaries:

```
:app      — Compose UI · ViewModel · navigation · permission requests · manual DI (AppContainer)
:data     — Room · DataStore · calendar/notification adapters · JSON backup · WebDAV sync/update
:domain   — pure-Kotlin models · use cases · port interfaces · domain policies (no Android dependency)
```

The dependency direction is always `:app → :domain`, `:app → :data`, `:data → :domain` — no reverse dependencies. `:domain` is a pure Kotlin module whose unit tests run directly on the JVM; an architecture guard test (`ArchitectureGuardTest`) enforces that `:app` may only reference `:data` implementations from `AppContainer.kt`.

### Privacy & security

- All certificate data is stored only in the local Room database; the app **collects and uploads nothing** to its own server.
- WebDAV credentials are encrypted at rest with Android Keystore; the key never leaves the system secure area.
- Cloud sync and update checks connect only to the user-configured WebDAV server; no network requests are made when unconfigured.
- The feedback email is a placeholder and can be replaced in [AboutScreen.kt](app/src/main/kotlin/com/billform/cdmanager/ui/settings/AboutScreen.kt).

### License

MIT
