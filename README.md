# Xiaomi Smart Home Panel

A local-first Android wall tablet dashboard for Xiaomi smart-home devices.

## Target devices
- Xiaomi Robot Vacuum S10 (firmware 4.3.9_0040)
- Mijia Air Purifier 4 Compact

## Initial configuration
- Kotlin + Jetpack Compose
- Landscape tablet UI, designed for an 8-inch display
- Minimum Android 8.0 (API 26)
- Compile SDK 36
- Package: `com.athuls.xiaomismarthome`

## Current status
Version 0.1.0 is the initial dashboard scaffold. Device cards are intentionally non-interactive placeholders until local protocol support, device identity and authentication are verified.

## Local-first design
The intended runtime architecture is direct LAN communication. Xiaomi account/cloud access may be needed during initial token extraction or provisioning, but the finished panel should not require Xiaomi cloud for supported everyday controls.

## Build
Open the repository root in Android Studio, allow Gradle sync, then run the `app` configuration on an Android tablet or emulator.
