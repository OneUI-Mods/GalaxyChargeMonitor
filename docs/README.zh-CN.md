# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

一款只读应用，用于查看 Galaxy 设备的充电状态以及当前限制充电速度的控制因素。不包含修改充电设置或温控保护的功能。

## 系统要求与安装

需要 Android 15（API 35）及以上版本（`minSdk = 35`，`targetSdk = 37`）。

1. 从 [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) 或 [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases) 安装已签名的正式版 APK。
2. 打开应用即可在无 root 情况下查看 Android 提供的电池基础信息。
3. 如需查看详细温度、充电控制与配置表，请点击**使用 root 连接**并在 root 管理器中授权。无需注册 Xposed/Vector，也无需重启。

可读取与解析的范围取决于 Galaxy 机型和固件；无法读取的值绝不会用其他机型数据填充。

## 显示内容

- **充电速度原因**：区分驱动上报的温控生效、电池电流上限与分段充电配置匹配以及直充恒压（CV）阶段，对推断原因标明“推断”。
- **电池与温度**：显示电池侧净功率、电压、电流、电量，以及电池、LRP、充电 IC、USB 等传感器温度。
- **充电控制**：查看直充状态与阶段、输入电流上限（ICL）、电池电流上限（FCC）、生效的控制投票与驱动采用结果。
- **温控配置**：查看本机触发与恢复温度，并在 45W / 60W 等 LRP 表中对比亮屏与息屏配置。
- **充电配置**：按名称、说明、单位或数值搜索设备配置项，并可检查原始字节数据。
- **历史记录**：以最多 360 个采样点的折线图展示当前会话的电池侧净功率与温度，可点击**导出 JSON** 保存记录。

## 外观与许可证

支持 Material 3 浅色/深色主题，可在**信息**标签页切换 **Material You** 动态取色；在**开源许可证**中可全屏检索和复制应用及依赖库许可证文本。

## 支持语言

应用完整支持以下 10 种语言。在 Android 13 及以上系统中，还可通过系统“应用语言”设置（设置 → 应用 → Galaxy Charge Monitor → 语言）单独设置本应用语言。

- 英语（`en`）
- 日语（`ja`）
- 韩语（`ko`）
- 简体中文（`zh-CN`）
- 繁体中文（`zh-TW`）
- 俄语（`ru`）
- 葡萄牙语（巴西）（`pt-BR`）
- 印度尼西亚语（`id`）
- 土耳其语（`tr`）
- 西班牙语（`es`）

## 数值说明、功耗与隐私

- 电池电压 × 电流表示进出电池的净功率，不同于 USB 输入功率或充电器端测得功率；ICL 与 FCC 均为上限值而非实测电流。
- 仅在应用处于前台可见时进行监控，不使用常驻服务或 WakeLock；未充电时采样间隔不低于 10 秒。
- 无网络权限；导出 JSON 生成的临时文件在保存完成或取消后立即删除，绝不向任何充电控制或系统设置写入数据。

## 正式版 APK 与开发文档

正式版 APK 通过 R8 压缩代码与资源、启用 DEX 压缩、剔除冗余元数据、仅保留上述 10 种语言并采用 V2/V3 签名以保持精简。

构建、验证与签名请参阅[开发者指南](DEVELOPMENT.md)与[构建环境](build-environment.md)。问题反馈请提交至 [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues)。

本应用基于 [MIT 许可证](../LICENSE) 发布，并非三星官方应用。

[OneUI Mods 应用目录](https://github.com/OneUI-Mods)

## 支持开发

如果这个项目对你有帮助，欢迎通过 [GitHub Sponsors](https://github.com/sponsors/ryuya0124) 支持我的开发工作。

[![支持开发](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
