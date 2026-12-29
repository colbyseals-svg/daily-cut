# Daily Cut v6 (Native Android APK)

A self-contained, offline-first Android spending tracker with built-in native `NotificationListenerService` card-alert capture—matching only notifications that contain a `$` amount **and** one of your configured card numbers or keywords.

## What's New in v6
- **Initial Setup Wizard:** Set your daily spending limit and configure as many cards as needed (provider, Credit vs. Debit, credit card statement closing day, alert match numbers & keywords). Manual Cash entry is built in by standard.
- **Strict Card-Rule Alert Matching:** Replaces the `$` catch-all with user-defined card numbers & keywords across bank apps, Google Wallet, SMS, and email alerts.
- **Reversible Sweeps:** Sweep unused rollover into your Savings Jar and undo/unsweep individual sweeps or return a partial amount anytime.
- **Credit Card Statement Cycles:** Track each credit card by its billing cycle and get a statement-day confirmation banner to sweep rollover cleanly.

## Build Your APK on GitHub (No Local Setup)
1. Push changes to `main` (or trigger manually via **Actions → Build Daily Cut v6 APK → Run workflow**).
2. Once the green checkmark appears (~2–3 minutes), scroll down to **Artifacts** and download **DailyCut-v6-APK**.
3. Unzip on your Android phone and tap `app-debug.apk` to install.
4. Inside Daily Cut, complete setup and tap **Enable** to grant Notification Access.
