# 5G Guard - User Troubleshooting Guide

## 1. Monitoring stops after reboot or screen-off

- Open **Settings > Monitoring and permissions > Monitoring health** inside 5G Guard to check for missing permissions, disabled notification channels, or battery optimization restrictions.
- Enable **Auto-start after reboot** if you want monitoring to resume automatically on device boot.
- On OEM Android builds (OxygenOS, ColorOS, OneUI, MIUI/HyperOS), set Android's battery setting for 5G Guard to **Unrestricted** or **Don't optimize** if the foreground service is killed overnight.

## 2. 5G-to-4G alerts feel too frequent or too quiet

- Switch between **Sensitive**, **Balanced**, **Minimal**, or **Custom** profiles under **Settings > Alerts & profiles**.
- Increase the fallback delay if brief elevator/indoor handovers trigger unwanted notifications.
- Use **Stay on 4G** on a fallback notification to suppress reminders for that incident until 5G returns and stabilizes.

## 3. App-wise data usage is empty or differs from carrier billing

- Grant **Usage Access** (`PACKAGE_USAGE_STATS`) from **Activity > Usage** or **Settings > Monitoring and permissions**.
- Android's `NetworkStatsManager` reports device-level UID counters that may lag behind live traffic, combine shared UIDs, and differ from carrier billing cycles.

## 4. Signal readings (`RSRP`, `RSRQ`, `SINR`) show unavailable

- Some devices or Android builds restrict detailed cell signal info unless the app is in the foreground or phone permissions are active. Availability varies by modem and OEM.

## 5. Reporting an issue safely

Before sharing logs or screenshots on GitHub Issues:
- Remove phone numbers, IMEI/IMSI, SIM subscription IDs, IP addresses, and personal app-usage details.
- Include your **5G Guard version** (e.g., `2.0.1 (12)`), **Android version**, **device model**, and reproduction steps.
