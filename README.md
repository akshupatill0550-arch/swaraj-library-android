# 📚 Swaraj Library Management System — Android App

A modern, real-time study space and student seat management Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **WorkManager**, **Firebase Authentication**, and **Firebase Cloud Firestore**.

![Android](https://img.shields.io/badge/Platform-Android-green.svg)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-purple.svg)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-blue.svg)
![Firebase](https://img.shields.io/badge/Database-Firebase%20Firestore-orange.svg)
![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)

---

## ✨ Features Overview

### 🔔 Automated Notification & Monthly Reminder Engine
- **Background Daily Checks (`WorkManager` + `BootReceiver`)**: Automatically evaluates all 30-day memberships every 6 hours and immediately on app start/device reboot.
- **Role-Isolated System & On-Screen Notifications**:
  - **Admin Alerts**: Proactive notifications when memberships expire, end today, are ending within the reminder window (configurable `1–7` days), or have `PENDING` fees.
  - **Student Reminders**: Students can link their phone/seat on the Student Portal to get personal membership due/expiry reminders plus general library announcements without exposing private data.
- **Notification & Reminder Center**: Live unread badge, in-app alert banners, Android 13+ permission controls, broadcast announcements, and 1-tap **"Notify App" / "WhatsApp Remind" / "Renew"** actions.

### 👤 Student Portal (Public & Privacy-First)
- **Live Seat Availability Matrix**: Instant view of **358 seats** across **5 study halls** (`Hall 1`, `Hall 2`, `Hall 3`, `Hall 4`, `Hall 5`) with real-time occupancy updates and seat filters.
- **Personal Seat Pass & Fee Tracker**: Link by registered phone number or Hall + Seat to track days remaining, next renewal date, and fee status.
- **Seat Details & WhatsApp Inquiry**: Interactive seat modal listing amenities (5G WiFi, Charging, LED Light, Filtered Water, Silent Zone) and direct WhatsApp inquiry to the Admin.

### 🛡️ Admin Portal (Complete Library Operations)
- **Firebase Auth Protected Access**: Role-based authentication backed by granular `firestore.rules`.
- **Seat, Hall Transfer & Shift CRUD**: Admit students, prevent seat double-booking collisions, transfer seats across halls, record Study Shifts (`Full Day`, `Morning`, `Afternoon`, `Evening`, `Night`), Payment Mode (`Cash`, `UPI`, `Card`), and Exam Prep Goals.
- **Revenue & Fee Analytics (`RevenueScreen`)**: Live collected vs. pending billing totals, Cash vs. UPI counts, hall-by-hall utilization breakdown, and automated payment/renewal audit logs.
- **Digital Fee Receipts & WhatsApp Automation**: Share formatted fee receipts and pre-filled WhatsApp payment reminders (with optional UPI ID) in one tap.

---

## 🏛️ Study Hall Configuration

| Study Hall | Total Seats | Seat Type | Cooling | Monthly Fee |
| :--- | :---: | :---: | :---: | :---: |
| **Hall 1** | 77 | Desk | ❄️ AC | ₹800 / mo |
| **Hall 2** | 73 | Desk | ❄️ AC | ₹800 / mo |
| **Hall 3** | 84 | Desk | Non-AC | ₹800 / mo |
| **Hall 4** | 70 | Desk | Non-AC | ₹700 / mo |
| **Hall 5** | 54 | Desk | Non-AC | ₹800 / mo |
| **Total Capacity** | **358 Seats** | — | — | — |

---

## 🛠️ Technology Stack & Architecture

- **Language**: Kotlin 2.1+
- **UI Framework**: Jetpack Compose with Material 3 (Declarative UI)
- **Background Scheduling**: AndroidX WorkManager + BootReceiver + Android Notification Channels
- **Authentication**: Firebase Authentication
- **Backend & Database**: Firebase Cloud Firestore (NoSQL Real-Time Sync)
- **Security**: Strict single-Admin `firestore.rules`, Keystore AES-256-GCM vault, UPI pinning & re-auth guard, `FLAG_SECURE`, Firebase App Check, and R8 obfuscation
- **Concurrency & Asynchrony**: Kotlin Coroutines & Flow
- **Build System**: Gradle 9.0+

---

## 🚀 Getting Started & Installation

### Prerequisites
- Android Studio Ladybug / Iguana or newer
- Android SDK 24+ (Compiled & Targeted up to API 36)
- JDK 17

### Clone & Build
```bash
git clone https://github.com/<your-username>/swaraj-library-android.git
./gradlew testDebugUnitTest assembleDebug
```

---

## 📄 License
This project is licensed under the MIT License.
