# 🗺️ TakeMe — Modern Android Navigation & Location Showcase

[![Release](https://img.shields.io/badge/Version-0.7.0-0A7EA4.svg?style=flat)](https://github.com/matiamb/TakeMe)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-purple.svg?style=flat&logo=kotlin)](https://kotlinlang.org)
[![Android Gradle Plugin](https://img.shields.io/badge/AGP-9.5.0-blue.svg?style=flat&logo=android)](https://developer.android.com/studio/releases/gradle-plugin)
[![Compose BOM](https://img.shields.io/badge/Jetpack%20Compose-2026.09.00-green.svg?style=flat&logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Dagger Hilt](https://img.shields.io/badge/Dagger%20Hilt-2.60.1-red.svg?style=flat&logo=dagger)](https://dagger.dev/hilt/)
[![Firebase](https://img.shields.io/badge/Firebase-Auth%20%26%20Firestore-FFCA28.svg?style=flat&logo=firebase&logoColor=black)](https://firebase.google.com)
[![MinSdk](https://img.shields.io/badge/MinSdk-28-brightgreen.svg?style=flat&logo=android)](https://developer.android.com/about/versions/pie)

**TakeMe** is an Android navigation and location-management application built as a hands-on learning and portfolio project, developed collaboratively with AI coding agents to practice modern Android architecture, iterative refactoring, and code review workflows.

What started as a traditional **XML + Model-View-Presenter (MVP)** prototype (preserved on the `archive/xml-mvp-baseline` branch) has been incrementally refactored and expanded into a **100% Jetpack Compose, Single-Activity, MVVM** application featuring real-time GPS navigation, off-route detection and rerouting, Firebase Authentication with Credential Manager, and dual cloud/local favorite route persistence.

> **Why this repo is structured this way:** The `archive/xml-mvp-baseline` branch preserves the original multi-Activity XML/MVP implementation so the full step-by-step migration—across 40+ commits and feature PRs up to `release/0.7.0`—can be inspected directly in Git history.

---
## 📱 Screenshots

<img width="250" height="550" alt="image" src="https://github.com/user-attachments/assets/a97c6e0d-9939-4fe5-81fd-eb8c5050ddfa" />
<img width="250" height="550" alt="image" src="https://github.com/user-attachments/assets/ea43452f-3b94-40ba-a68a-3b50c2bcbe05" />
<img width="250" height="550" alt="image" src="https://github.com/user-attachments/assets/86e15d74-d8b6-4af7-ace6-bc01a77d46a2" />
<img width="250" height="550" alt="image" src="https://github.com/user-attachments/assets/4ccf0e28-a4dd-43bd-87ad-cfc56bab60b0" />
<img width="250" height="550" alt="image" src="https://github.com/user-attachments/assets/d98df957-8658-4051-9b8b-53d32be34fcd" />
<img width="250" height="550" alt="image" src="https://github.com/user-attachments/assets/f7387c2f-7a52-4b8f-a26c-69e579dd646e" />

---

## 🔄 Evolution: From XML/MVP Baseline to Modern Android (`0.7.0`)

| Dimension | Legacy Baseline (`archive/xml-mvp-baseline`) | Current Release (`v0.7.0`) |
| :--- | :--- | :--- |
| **UI Toolkit** | 11 XML layouts, custom `ConstraintLayout` views, `RecyclerView` + Adapter | 100% Jetpack Compose with Material 3 custom light/dark theme & edge-to-edge layout |
| **Architecture** | MVP with 9 `Contract` interfaces & 6 Presenters | MVVM with `@HiltViewModel`, and Unidirectional Data Flow (UDF) |
| **Navigation** | 5 Activities, 3 Fragments, XML Navigation Graph & manual transitions | Single Activity (`MainActivity`) + Compose `NavHost`|
| **Dependency Injection** | Manual instantiation across Activities/Fragments | Dagger Hilt |
| **Map & Navigation** | Basic route drawing, hardcoded fallback locations | Live GPS tracking, dynamic route trimming, 3D tilted course-up camera, off-route rerouting, tap-to-navigate, arrival detection |
| **Place Search** | Unbiased Nominatim text query | Proximity-biased Nominatim search |
| **Authentication** | Firebase Auth (email & password login only) | Firebase Auth (Email/Password, Password Reset) + Google Sign-In + Guest mode |
| **Favorites Persistence** | Local Room queries | Cloud Firestore for signed-in users, Room for guests |

---

## 🏛️ System Architecture

TakeMe follows a layered **MVVM + Repository** architecture with Unidirectional Data Flow (UDF). Stateful turn-by-turn tracking is isolated in `NavigationTracker`.

```mermaid
flowchart TD
    MainActivity["MainActivity (Single Activity, Edge-to-Edge)"] --> NavHost["TakeMeNavHost (Compose Navigation)"]

    NavHost --> AuthScreens["LoginScreen / SignupScreen"]
    NavHost --> HomeScreen["HomeScreen (Scaffold + NavigationBar)"]
    NavHost --> WeatherScreen["WeatherReportScreen (Windy WebView)"]
    NavHost --> ArrivedScreen["ArrivedToDestinationScreen (Lottie + Save Dialog)"]

    HomeScreen --> FavTab["FavoritesScreen"]
    HomeScreen --> MapTab["MapScreen + MapCanvas (MapLibre)"]
    HomeScreen --> ProfileTab["ProfileScreen (Coil 3)"]

    AuthScreens --> AuthVM["LoginViewModel / SignupViewModel"]
    FavTab --> FavVM["FavoritesViewModel"]
    MapTab --> MapVM["MapViewModel"]
    ProfileTab --> ProfileVM["ProfileViewModel"]
    ArrivedScreen --> ArrivedVM["ArrivedToDestinationViewModel"]

    MapVM --> NavTracker["NavigationTracker (Sealed NavigationUiState)"]
    NavTracker --> NavHelpers["Pure Kotlin Helpers: RouteProgressCalculator, OffRouteDetector, NavigationBearingCalculator"]

    AuthVM --> AuthRepo["AuthRepository (Firebase Auth + Credential Manager)"]
    ProfileVM --> ProfileRepo["ProfileRepository (Firebase Auth + Credential Manager)"]
    MapVM --> MapRepo["MapRepository (FusedLocation + Retrofit)"]
    NavTracker --> MapRepo
    FavVM --> FavRepo["FavoriteRepository (Auth-Aware Router)"]
    ArrivedVM --> FavRepo

    MapRepo --> Location["FusedLocationProviderClient (callbackFlow)"]
    MapRepo --> RemoteApis["Nominatim (Search) & OSRM (Driving Routes)"]
    FavRepo --> Firestore["Cloud Firestore (Signed-In Users)"]
    FavRepo --> RoomDB["Room SQLite DB (Guest Users)"]
```

---

## ✨ Features

### 🗺️ Interactive Map & Real-Time Navigation
* **Interactive Vector Map**: Smooth map rendering with live user location tracking and clear, easy-to-read route lines.
* **Smart Place Search**: Search for destinations with results prioritized by proximity to your current location.
* **Tap-to-Navigate**: Tap anywhere on the map to drop a pin and get driving directions to that spot.
* **Route Preview & Active Navigation**: Preview the full route before heading out, then switch into a tilted, follow-ahead navigation view that updates the remaining path as you move.
* **Off-Route Rerouting**: Detects when you stray from the route and prompts you to recalculate a new path with one tap.
* **Arrival Screen**: Automatically detects when you reach your destination, plays a celebration animation, and lets you name and save the trip.
* **Quick Recenter & Permissions**: Re-center the map on your current position anytime, with guided prompts if location access is needed.

### 🔐 Authentication & Profile
* **Account Sign-In**: Supports email/password login, account registration, password reset, and Google Sign-In.
* **Guest Mode**: Skip sign-in and use navigation and local favorites right away.
* **User Profile**: Displays your account details and profile photo, with full sign-out support.

### ❤️ Favorite Routes
* **Save & Replay Trips**: Save routes with custom start and destination names and relaunch them on the map with a single tap.
* **Cloud & Local Sync**: Automatically syncs favorites to your account when signed in, or stores them locally on the device in guest mode.

### 🌦️ Live Weather Forecast
* **Built-In Weather Map**: Open a live Windy weather forecast centered on your current location straight from the map screen.
---

## 🛠️ Tech Stack & Major Libraries

* **[Jetpack Compose](https://developer.android.com/jetpack/compose) & Material 3** — Declarative UI, custom light/dark theme, and Navigation Compose
* **[Dagger Hilt](https://dagger.dev/hilt/)** — Dependency injection across ViewModels and repositories
* **[MapLibre GL](https://maplibre.org) & [OpenFreeMap](https://openfreemap.org)** — Vector map rendering and custom route/pin layers
* **[Firebase Auth & Cloud Firestore](https://firebase.google.com)** — Account authentication and real-time cloud-synced favorites
* **[Android Credential Manager](https://developer.android.com/identity/sign-in/credential-manager)** — Modern Google Sign-In flow
* **[Room](https://developer.android.com/training/data-storage/room)** — Local SQLite database for guest favorite routes
* **[Retrofit](https://square.github.io/retrofit/) & Gson** — Networking for OpenStreetMap Nominatim search and OSRM routing
* **[Google Play Services Location](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient)** — Live high-accuracy GPS updates
* **[Coil 3](https://coil-kt.github.io/coil/)** — Asynchronous profile image loading
* **[Lottie Compose](https://airbnb.io/lottie/#/android-compose)** — Vector loading and arrival animations

---

## ⚙️ Requirements

* **Android Studio** supporting **AGP 9.5 / Gradle 9.6** and **JDK 17**
* Android device or emulator running **API 28 (Android 9.0)+** with **Google Play Services** (for Fused Location & Credential Manager)
* A **Firebase project** with Authentication (Email/Password & Google) and Cloud Firestore enabled, plus your own `app/google-services.json` (excluded from version control)
* *(No Google Maps API key required—tiles use OpenFreeMap, search uses Nominatim, and routing uses OSRM)*

---

## 🚧 Known Scope & Future Roadmap

As an active learning & portfolio project, a few areas are intentionally scoped for future iterations:
* **Profile settings actions** (`Edit Profile`, `Change Password`, `Notifications`, etc.) and **Facebook Sign-In** currently have UI placeholders in place and are not yet wired to backends.
* **Turn-by-turn instructions & ETA**: OSRM route geometry is rendered and tracked live; step-by-step maneuver banners are planned next.
* **Expanded test coverage**: Adding ViewModel/Repository tests (using fake data sources & `kotlinx-coroutines-test`) alongside the existing geospatial unit tests.

---

## 📄 License

This is a personal project for learning and portfolio showcase purposes.
