# Galaxy Charge Monitor

[日本語](../README.md) · [English](../README.en.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Português (Brasil)](README.pt-BR.md) · [Bahasa Indonesia](README.id.md) · [Türkçe](README.tr.md) · [Español](README.es.md)

一款唯讀應用程式，用來檢視 Galaxy 裝置的充電狀態與限制充電速度的控制因素。不具備修改充電設定或溫控保護的功能。

## 系統需求與安裝

需要 Android 15（API 35）以上版本（`minSdk = 35`，`targetSdk = 37`）。

1. 從 [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) 或 [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases) 安裝已簽章的正式版 APK。
2. 開啟應用程式即可在無 root 狀態下檢視 Android 提供的基本電池資訊。
3. 如需查看詳細溫度、充電控制與設定表，請點擊**以 root 連線**並在 root 管理器中授權。不需註冊 Xposed／Vector，亦無須重新開機。

可讀取與解析的範圍取決於 Galaxy 機型與韌體；無法取得的數值不會以其他裝置資料補齊。

## 顯示內容

- **充電速度原因**：區分驅動程式回報的溫控採用、電池電流上限與階段充電設定相符以及直充定電壓（CV）模式，推論項目會標示為推論。
- **電池與溫度**：顯示電池端淨功率、電壓、電流、電量，以及電池、LRP、充電 IC、USB 等感測器溫度。
- **充電控制**：檢視直充狀態與階段、輸入電流上限（ICL）、電池電流上限（FCC）、作用中的控制投票與驅動程式採用結果。
- **溫度設定**：確認實機觸發與恢復溫度，並在 45W／60W 等 LRP 表中比較螢幕開啟與關閉設定。
- **充電設定**：依名稱、說明、單位或數值搜尋設定項目，並可檢視原始位元組資料。
- **歷史紀錄**：以最多 360 筆取樣點圖表呈現目前工作階段的電池端淨功率與溫度，可透過**匯出 JSON** 保存。

## 外觀與授權

支援 Material 3 淺色／深色主題與**資訊**分頁的 **Material You** 動態配色切換；在**開源授權**中可全螢幕檢索並複製應用程式與相依函式庫授權內文。

## 支援語言

本應用程式完整支援以下 10 種語言。在 Android 13 以上系統中，亦可透過系統原生的「應用程式語言」設定（設定 → 應用程式 → Galaxy Charge Monitor → 語言）單獨指定顯示語言。

- 英文（`en`）
- 日文（`ja`）
- 韓文（`ko`）
- 簡體中文（`zh-CN`）
- 繁體中文（`zh-TW`）
- 俄文（`ru`）
- 葡萄牙文（巴西）（`pt-BR`）
- 印尼文（`id`）
- 土耳其文（`tr`）
- 西班牙文（`es`）

## 數值意義、電力與資料

- 電池電壓 × 電流代表進出電池的淨功率，不同於 USB 輸入功率或充電器實測值；ICL 與 FCC 皆為上限值而非實測電流。
- 僅於應用程式在前景顯示時進行監控，不使用常駐服務或 WakeLock；非充電狀態下取樣間隔不少於 10 秒。
- 無網路權限；匯出 JSON 建立的暫存檔在傳輸完成或取消後立即刪除，絕不寫入任何充電控制或系統設定。

## 正式版 APK 與開發文件

正式版 APK 透過 R8 縮減程式碼與資源、DEX 壓縮、排除多餘中繼資料、僅保留上述 10 種語言並採用 V2/V3 簽章來維持精簡體積。

建置、驗證與簽章請參閱[開發者指南](DEVELOPMENT.md)與[建置環境](build-environment.md)。回報問題請至 [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues)。

本應用程式依 [MIT 授權](../LICENSE) 釋出，並非三星官方應用程式。

[OneUI Mods 應用程式目錄](https://github.com/OneUI-Mods)

## 支持開發

如果這個專案對你有幫助，歡迎透過 [GitHub Sponsors](https://github.com/sponsors/ryuya0124) 支持我的開發工作。

[![支持開發](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
