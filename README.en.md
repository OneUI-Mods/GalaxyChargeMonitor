# Galaxy Charge Monitor

[日本語](README.md) · [English](README.en.md) · [한국어](docs/README.ko.md) · [简体中文](docs/README.zh-CN.md) · [繁體中文](docs/README.zh-TW.md) · [Русский](docs/README.ru.md) · [Português (Brasil)](docs/README.pt-BR.md) · [Bahasa Indonesia](docs/README.id.md) · [Türkçe](docs/README.tr.md) · [Español](docs/README.es.md)

Galaxy Charge Monitor is a read-only app that shows your Galaxy’s charging status and which controls are limiting charging speed. It cannot change charging settings or thermal protection.

## Requirements and setup

Requires Android 15 (API 35) or later (`minSdk = 35`, `targetSdk = 37`).

1. Install the signed release APK from [OneUI Mods Manager](https://github.com/OneUI-Mods/OneUIModsManager) or [Releases](https://github.com/OneUI-Mods/GalaxyChargeMonitor/releases).
2. Open the app to see basic battery information from Android. No root access is needed for these readings.
3. For detailed temperatures, controls, and settings tables, tap **Connect with root** and grant access in your root manager. No Xposed or Vector registration is required, and you can use the app without rebooting.

Available readings and how much the app can interpret depend on the Galaxy model and firmware. The app never fills gaps with values from another device.

## What it shows

- **Charging speed.** The app distinguishes driver-reported thermal control selection, a battery current limit that matches a staged charging setting, and constant-voltage mode during direct charging. It labels inferred explanations.
- **Battery and temperatures.** View net battery-side power, voltage, current, charge level, and temperatures for the battery, LRP, charger IC, USB, and other sensors.
- **Charging controls.** Check the direct charging state and stage, input current limit (ICL), battery current limit (FCC), active control votes, and the driver’s selections.
- **Thermal settings.** Check the device’s activation and recovery temperatures. Compare screen-on and screen-off settings in LRP tables such as 45 W and 60 W.
- **Charging settings.** Search by Japanese or English name, description, unit, or value and inspect the original bytes. If monitoring is paused, resume it before refreshing the table.
- **History.** Graphs show up to 360 samples of net battery-side power and temperature from the current session. To keep the history, tap **Export JSON**.

## Appearance and licenses

The app offers Material 3 light and dark themes. On supported devices, use **Material You** on the **Info** tab to turn wallpaper-based dynamic colors on or off. Dynamic colors are on by default. The app uses its standard blue theme when they’re off or unavailable.

Open **Open-source licenses** on the **Info** tab to view licenses for the app and its dependencies in the same full-screen interface. You can search the list and copy the text of an open license.

## Supported languages

The app supports all 10 languages below. On Android 13 and later, you can also set the app language independently of the system language via Android’s per-app language settings (**Settings → Apps → Galaxy Charge Monitor → Language**).

- English (`en`)
- Japanese (`ja`)
- Korean (`ko`)
- Simplified Chinese (`zh-CN`)
- Traditional Chinese (`zh-TW`)
- Russian (`ru`)
- Portuguese (Brazil) (`pt-BR`)
- Indonesian (`id`)
- Turkish (`tr`)
- Spanish (`es`)

## Interpreting values

- **Power and current.** Battery voltage × current gives the net power flowing into or out of the battery. This differs from USB input power or a wattmeter reading at the charger. ICL and FCC are the configured limits for input and battery current, respectively. Neither measures actual current.
- **Temperature and controls.** LRP tables such as 45 W and 60 W are for comparison. The app does not use measured wattage to determine which table is active. It shows whether a temperature threshold was crossed separately from whether a control vote is active.
- **Settings tables.** A setting can exist even when its conditions don’t currently apply. For some entries, the conditions corresponding to each array index are still unknown. The app stores tables in its internal storage and shows when they were updated and whether the values are fresh or cached.

## Power and data

Monitoring runs only while the app is visible in the foreground and stops in the background. The app uses no persistent service or wake lock. You can adjust the sampling interval. When the battery isn’t charging, samples are at least 10 seconds apart. The app keeps history in memory and leaves gaps when monitoring stops.

The app has no network permission. When you tap **Export JSON**, the app saves the current history and settings to a temporary file in its private storage. It deletes this file after copying the data to your chosen location or when you cancel. It never writes to charging controls, system settings, services, or thermal protection.

## Release APK and development guides

The release APK stays small by using R8 to shrink code and resources, compressing DEX files, excluding unnecessary metadata, including only the 10 supported locales, and applying V2/V3 signing.

For building, verification, and signing, see the [developer guide](docs/DEVELOPMENT.md) and [build environment](docs/build-environment.md). Report issues through [Issues](https://github.com/OneUI-Mods/GalaxyChargeMonitor/issues).

The app is available under the [MIT License](LICENSE). It is not an official Samsung app.

[OneUI Mods app catalog](https://github.com/OneUI-Mods)

## Support development

If this project helps you, consider supporting my work on [GitHub Sponsors](https://github.com/sponsors/ryuya0124).

[![Support development](https://img.shields.io/badge/Sponsor-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white)](https://github.com/sponsors/ryuya0124)
