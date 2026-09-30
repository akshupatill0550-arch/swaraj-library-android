# 📚 Swaraj Library Management System — Android App

A modern, real-time study space and student seat management Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, and **Firebase Cloud Firestore**.

![Android](https://img.shields.io/badge/Platform-Android-green.svg)
![Kotlin](https://img.shields.io/badge/Language-Kotlin-purple.svg)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-blue.svg)
![Firebase](https://img.shields.io/badge/Database-Firebase%20Firestore-orange.svg)
![License](https://img.shields.io/badge/License-MIT-lightgrey.svg)

---

## ✨ Features Overview

### 👤 Student Portal (Public & Privacy-First)
- **Live Seat Availability Matrix**: Instant view of 220+ seats across 3 study halls with real-time occupancy updates.
- **Study Hall Exploration**: Detailed breakdown of Hall amenities (AC vs. Non-AC, Desk vs. Bench, pricing per month).
- **Seat Details Dialog**: Interactive popups showing seat number, amenities (WiFi, Power Socket, LED Lamp, RO Water), and admission availability without exposing private student records.

### 🛡️ Admin Portal (Secure Management)
- **Secure Authentication**: SHA-256 encrypted master access for library administrators.
- **Seat & Student CRUD**: Register new admissions, reassign seats, edit phone numbers, and record notes.
- **30-Day Automated Billing Lifecycle**: Real-time tracking of 30-day subscription renewals with visual status indicators:
  - 🟢 **Active / Paid**: Valid ongoing membership.
  - 🟠 **Expiring Soon**: 2-day reminder window.
  - 🟡 **Expiring Today**: Immediate renewal required.
  - 🔴 **Overdue / Expired**: Actionable alert for seat vacation.
- **Direct Student Communication**: One-tap native shortcuts to **Call** or open direct **WhatsApp Chat** for fee reminders.

---

## 🏛️ Study Hall Configuration

| Study Hall | Total Seats | Seat Type | Cooling | Monthly Fee |
| :--- | :---: | :---: | :---: | :---: |
| **Hall 1** | 77 | Desk | ❄️ AC | ₹800 / mo |
| **Hall 2** | 73 | Bench | ❄️ AC | ₹800 / mo |
| **Hall 3** | 70 | Desk | Non-AC | ₹700 / mo |
| **Total Capacity** | **220 Seats** | — | — | — |

---

## 🛠️ Technology Stack & Architecture

- **Language**: Kotlin 2.0+
- **UI Framework**: Jetpack Compose with Material 3 (Declarative UI)
- **Authentication**: Firebase Authentication (Email/Password Auth for Admin)
- **Backend & Database**: Firebase Cloud Firestore (NoSQL Real-Time Sync)
- **Security**: Granular Firestore Security Rules (`request.auth != null` for write protection)
- **Concurrency & Asynchrony**: Kotlin Coroutines & StateFlow
- **Architecture**: MVVM / Clean Repository Pattern
- **Build System**: Gradle 9.0+

---

## 🔒 Production Security & Firestore Rules

The project implements role-based security directly at the cloud database level (`firestore.rules`):

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    
    // Public read for students, authenticated write protection for Admin
    match /students/{studentId} {
      allow read: if true;
      allow write: if request.auth != null;
    }
    
    // Admin configurations restricted to authenticated admin
    match /settings/{docId} {
      allow read, write: if request.auth != null;
    }
  }
}
```

---

## 🔐 Environment & Key Security

- **Zero Hard-Coded Secrets**: No API keys, administrative passwords, or sensitive credentials are hard-coded in Kotlin source code or `gradle.properties`.
- **Runtime Authentication**: Admin access uses live runtime authentication via **Firebase Authentication** with SHA-256 password hashing.
- **Client Configuration**: Firebase client connectivity is configured standardly via `google-services.json`, with all data protected at the cloud level by `firestore.rules`.

---

## 🚀 Getting Started & Installation

### Prerequisites
- Android Studio Ladybug / Iguana or newer
- Android SDK 26+ (Tested up to Android 15 / API 35)
- JDK 17 or JDK 21

### Clone & Build
```bash
# Clone repository
git clone https://github.com/<your-username>/swaraj-library-android.git

# Open project in Android Studio
# Run on connected Android device or Emulator
./gradlew assembleDebug
```

---

## 📄 License
This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
