# GesundMe 📊

<div align="center">

**A modern Android weight tracking application built with Clean Architecture and Jetpack Compose**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-blue.svg)](https://kotlinlang.org/)
[![Android](https://img.shields.io/badge/Android-9%2B-green.svg)](https://www.android.com/)
[![Compose](https://img.shields.io/badge/Compose-2024.09.00-orange.svg)](https://developer.android.com/jetpack/compose)

</div>

---

## 📱 Introduction

**GesundMe** is a comprehensive weight tracking application designed to help users monitor their weight progress over time. Built with modern Android development practices, the app provides an intuitive interface for recording weight entries, analyzing trends, and viewing detailed statistics.

The application follows **Clean Architecture** principles, ensuring maintainability, testability, and scalability for future enhancements such as nutrition tracking, workout planning, and wearable device integration.

### Key Highlights

- 🏗️ **Clean Architecture** - Properly layered architecture with clear separation of concerns
- 🎨 **Modern UI** - Built with Jetpack Compose and Material 3 design
- 📊 **Data Visualization** - Interactive charts with trend analysis
- 🧪 **Well Tested** - Comprehensive unit test coverage for domain layer
- 🚀 **Production Ready** - Optimized with ProGuard/R8 and best practices

---

## ✨ Features

### Core Functionality

- **📝 Weight Entry Management**

  - Add weight entries for current or past dates
  - View complete list of all weight entries
  - Edit existing weight entries (weight, date, and time)
  - Delete weight entries with confirmation dialog
  - Access to entries list from main screen
  - Recent entries preview (latest 5) on main screen
  - Unlimited entries per day
  - Automatic validation (weight > 0, no future dates)
  - **Date Selection**: Calendar picker with year/month/day selection for past dates
  - **Time Input**: Manual time entry with validation (00:00-23:59 format)
  - **Flexible Input**: Supports both comma and period as decimal separator (e.g., 81,2 or 81.2)

- **📊 Statistics & Analytics**

  - View statistics for multiple time periods:
    - Day
    - Week
    - Month (default)
    - 6 Months
    - Year
    - Max (entire period from first entry to present)
  - Comprehensive metrics:
    - Minimum weight
    - Maximum weight
    - Average weight
    - BMI calculation (based on user height)
    - Weight change vs previous period
    - Total weight change over time

- **📈 Interactive Charts**

  - Visualize weight trends over time
  - Highlight minimum and maximum points
  - Display average weight trend line (dashed)
  - Support for multiple time periods
  - Unit conversion (KG/LBS) for display
  - **Touch Interaction**: Tap or drag on the chart to view specific date and weight values
  - **Date Format**: Timestamps displayed in dd.mm format (e.g., 26.12)
  - **Interactive Tooltip**: Real-time display of date and weight when interacting with the chart

- **⚙️ User Settings**
  - Weight unit preference (KG/LBS)
  - Height configuration (for BMI calculation)
  - Persistent settings via DataStore
  - Success message feedback on save

- **🧭 Navigation**
  - Bottom navigation bar for easy access to main screens
  - Home screen (house icon)
  - Statistics screen (chart icon)
  - Settings screen (gear icon)
  - Seamless navigation between screens

### Technical Features

- **Offline First** - All data stored locally using Room database
- **Reactive UI** - Built with Kotlin Flow and StateFlow
- **Dependency Injection** - Hilt for clean dependency management
- **Type Safety** - Full Kotlin with strict null safety

---

## 🏗️ Architecture

GesundMe follows **Clean Architecture** principles, organizing code into three distinct layers:

```
┌─────────────────────────────────────────────────────────────┐
│                    PRESENTATION LAYER                        │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │   Compose    │  │  ViewModels  │  │  UI States   │      │
│  │     UI       │  │              │  │              │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│                          │                                   │
│                          ▼                                   │
└─────────────────────────────────────────────────────────────┘
                            │
                            │ Uses
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                      DOMAIN LAYER                            │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │  Use Cases   │  │    Models    │  │  Repository   │      │
│  │              │  │              │  │  Interfaces   │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│         │                  │                   │              │
│         │                  │                   │              │
│         └──────────────────┴───────────────────┘              │
│                          │                                   │
│                    Pure Kotlin                                │
│              (No Android Dependencies)                         │
└─────────────────────────────────────────────────────────────┘
                            │
                            │ Implements
                            ▼
┌─────────────────────────────────────────────────────────────┐
│                       DATA LAYER                              │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐      │
│  │ Repositories│  │   Room DB    │  │  DataStore   │      │
│  │             │  │              │  │              │      │
│  │  (Impl)     │  │  Entities    │  │  Preferences │      │
│  │             │  │  DAOs        │  │              │      │
│  └──────────────┘  └──────────────┘  └──────────────┘      │
│         │                  │                   │              │
│         └──────────────────┴───────────────────┘              │
│                          │                                   │
│                    Mappers                                   │
│              (Domain ↔ Entity)                               │
└─────────────────────────────────────────────────────────────┘
```

### Layer Responsibilities

#### **Presentation Layer**

- **Compose UI**: Stateless composables for user interface
- **ViewModels**: Manage UI state, handle user interactions, delegate to use cases
- **UI States**: Immutable data classes representing screen state

#### **Domain Layer** (Pure Kotlin)

- **Use Cases**: Single-responsibility business logic operations
- **Models**: Domain entities (WeightEntry, UserSettings, WeightStatistics)
- **Repository Interfaces**: Contracts for data operations

#### **Data Layer**

- **Repository Implementations**: Concrete implementations using Room and DataStore
- **Room Database**: Local persistence with entities and DAOs
- **DataStore**: User preferences storage
- **Mappers**: Convert between domain models and data entities

### Architecture Benefits

✅ **Testability** - Domain layer is pure Kotlin, easily testable  
✅ **Maintainability** - Clear separation of concerns  
✅ **Scalability** - Easy to add new features without breaking existing code  
✅ **Independence** - Domain layer independent of frameworks

---

## 🛠️ Tech Stack

### Core Technologies

| Category          | Technology          | Version    |
| ----------------- | ------------------- | ---------- |
| **Language**      | Kotlin              | 2.0.21     |
| **UI Framework**  | Jetpack Compose     | 2024.09.00 |
| **Design System** | Material 3          | Latest     |
| **Architecture**  | Clean Architecture  | -          |
| **DI Framework**  | Hilt                | 2.51.1     |
| **Database**      | Room                | 2.6.1      |
| **Preferences**   | DataStore           | 1.1.1      |
| **Async**         | Coroutines + Flow   | 1.9.0      |
| **Charts**        | Vico Compose Charts | 1.13.0     |

### Development Tools

- **Build System**: Gradle Kotlin DSL
- **Code Generation**: KSP (Kotlin Symbol Processing)
- **Serialization**: Kotlin Serialization
- **Minification**: ProGuard/R8

### Testing

- **Unit Testing**: JUnit 4
- **Mocking**: Mockito + Mockito Kotlin
- **Flow Testing**: Turbine
- **Test Coverage**: ≥30% for domain layer

### Android Requirements

- **Min SDK**: 28 (Android 9.0)
- **Target SDK**: 36 (Latest stable)
- **Compile SDK**: 36

---

## 🚀 Build Instructions

### Prerequisites

- **Android Studio** Hedgehog (2023.1.1) or later
- **JDK** 11 or higher
- **Android SDK** with API level 36
- **Gradle** 8.13.1+ (included via wrapper)

### Setup Steps

1. **Clone the repository**

   ```bash
   git clone https://github.com/yourusername/GesundMe.git
   cd GesundMe
   ```

2. **Open in Android Studio**

   - Launch Android Studio
   - Select "Open an Existing Project"
   - Navigate to the cloned directory

3. **Sync Gradle**

   - Android Studio will automatically sync Gradle
   - Wait for dependencies to download

4. **Build the project**

   ```bash
   ./gradlew build
   ```

   Or use Android Studio's Build menu → "Make Project"

5. **Run the app**
   - Connect an Android device or start an emulator (API 28+)
   - Click the "Run" button or press `Shift + F10`

### Build Variants

- **Debug**: Development build with debugging enabled
- **Release**: Production build with ProGuard/R8 enabled

### Running Tests

```bash
# Run all unit tests
./gradlew test

# Run tests for a specific module
./gradlew :app:testDebugUnitTest

# Generate test coverage report
./gradlew :app:testDebugUnitTest --continue
```

---

## 📸 Screenshots

> **Note**: Screenshots will be added once the UI is finalized.

### Main Screen

<!-- ![Main Screen](screenshots/main_screen.png) -->

_Displays last recorded weight, recent entries list (latest 5), and quick access to add new entries or view all entries._

### Add/Edit Weight Screen

<!-- ![Add Weight Screen](screenshots/add_weight_screen.png) -->

_Add/edit weight entry screen with date picker, time input, and weight entry fields. Supports past date selection and flexible decimal input._

### Statistics Screen

<!-- ![Statistics Screen](screenshots/statistics_screen.png) -->

_Comprehensive statistics with period selection (Day, Week, Month, 6 Months, Year, Max), interactive charts, and detailed metrics including min/max, average, BMI, and weight changes._

### Chart View

<!-- ![Chart View](screenshots/chart_view.png) -->

_Interactive weight trend chart with touch/drag support. Tap or drag to view specific date and weight values. Dates displayed in dd.mm format._

---

## 🗺️ Roadmap

### ✅ Completed (MVP v1.0)

- [x] Clean Architecture implementation
- [x] Weight entry CRUD operations
- [x] Statistics calculation and display
- [x] Interactive charts with Vico
- [x] User settings (weight unit, height)
- [x] Unit tests for domain layer
- [x] Material 3 UI design
- [x] Date picker dialog with calendar selection (year/month/day)
- [x] Time input field with validation (00:00-23:59)
- [x] Support for past date/time selection in weight entries
- [x] Comma/period decimal separator support in weight input
- [x] Enhanced chart interactivity with touch/drag tooltips
- [x] Chart date format updated to dd.mm format
- [x] Weight entries list view with edit/delete functionality
- [x] Bottom navigation bar for main screens
- [x] Recent entries preview on main screen
- [x] "Max" period option for statistics (entire period)
- [x] System UI insets handling (status bar, navigation bar)

### 📋 Planned Features

#### Short Term (v1.1 - v1.2)

- [ ] **Export/Import** - CSV export and import functionality
- [ ] **Weight Goals** - Set and track weight goals
- [ ] **Reminders** - Daily/weekly weight entry reminders
- [ ] **Dark Theme** - Complete dark mode support
- [ ] **Widgets** - Home screen widgets for quick entry

#### Medium Term (v2.0)

- [ ] **Nutrition Tracking** - Log meals and calories
- [ ] **Workout Planner** - Exercise routines and tracking
- [ ] **Sleep Analysis** - Sleep quality and duration tracking
- [ ] **Health Connect Integration** - Sync with Google Health Connect
- [ ] **Wearable Support** - Integration with Wear OS devices

#### Long Term (v3.0+)

- [ ] **Cloud Sync** - Multi-device synchronization
- [ ] **AI Trend Prediction** - ML-based weight trend forecasting
- [ ] **Social Features** - Share progress with friends
- [ ] **Web Dashboard** - React or KMP Compose Web interface
- [ ] **Multi-language Support** - Internationalization

### Architecture Enhancements

- [ ] **Multi-module Architecture** - Split into feature modules
- [ ] **Repository Pattern Expansion** - Remote data sources
- [ ] **Caching Strategy** - Implement offline-first with sync
- [ ] **Analytics** - User behavior tracking (privacy-focused)

---

## 📁 Project Structure

```
app/
├── src/
│   ├── main/
│   │   ├── java/com/n0wa/gesundme/
│   │   │   ├── data/                    # Data Layer
│   │   │   │   ├── datastore/          # DataStore implementation
│   │   │   │   ├── local/              # Room database
│   │   │   │   │   ├── dao/           # Data Access Objects
│   │   │   │   │   ├── db/            # Database class
│   │   │   │   │   ├── entity/        # Room entities
│   │   │   │   │   └── migrations/    # Database migrations
│   │   │   │   ├── mapper/            # Domain ↔ Entity mappers
│   │   │   │   └── repository/       # Repository implementations
│   │   │   ├── domain/                 # Domain Layer (Pure Kotlin)
│   │   │   │   ├── model/             # Domain models
│   │   │   │   ├── repository/        # Repository interfaces
│   │   │   │   └── usecase/           # Use cases
│   │   │   ├── di/                     # Dependency Injection
│   │   │   │   ├── DatabaseModule.kt
│   │   │   │   ├── RepositoryModule.kt
│   │   │   │   └── UseCaseModule.kt
│   │   │   ├── presentation/          # Presentation Layer
│   │   │   │   ├── components/        # Reusable UI components
│   │   │   │   ├── navigation/        # Navigation setup
│   │   │   │   ├── screens/           # Screen composables
│   │   │   │   ├── util/              # UI utilities
│   │   │   │   └── viewmodel/         # ViewModels
│   │   │   └── ui/                     # Theme and styling
│   │   └── res/                        # Resources
│   └── test/                           # Unit tests
│       └── java/com/n0wa/gesundme/
│           └── domain/usecase/        # Use case tests
└── build.gradle.kts                   # Module build file
```

---

## 🧪 Testing

### Test Coverage

The project maintains **≥30% test coverage** for the domain layer, focusing on business logic validation.

### Running Tests

```bash
# Run all tests
./gradlew test

# Run with coverage
./gradlew testDebugUnitTest jacocoTestReport
```

### Test Structure

- **Unit Tests**: Domain use cases (JUnit + Mockito + Turbine)
- **Integration Tests**: Repository implementations (planned)
- **UI Tests**: Compose UI testing (planned)

---

## 📝 Code Quality

### Standards

- ✅ **Clean Architecture** compliance
- ✅ **SOLID Principles** adherence
- ✅ **Kotlin Coding Conventions** followed
- ✅ **No business logic in UI** files
- ✅ **Pure domain layer** (no Android dependencies)
- ✅ **Comprehensive documentation**

### Linting

The project uses Android Lint with strict rules. No linter errors or warnings.

---

## 🤝 Contributing

Contributions are welcome! Please follow these guidelines:

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

### Code Style

- Follow Kotlin coding conventions
- Maintain Clean Architecture principles
- Write unit tests for new use cases
- Update documentation as needed

---

---

## 👤 Author

**Dmytro Kyselov**

- GitHub: [@n0ah-n0wa](https://github.com/n0ah-n0wa)

---

## 🙏 Acknowledgments

- **Vico Charts** - For the excellent Compose charting library
- **Android Jetpack Team** - For Compose, Room, and other amazing libraries
- **Clean Architecture** - Robert C. Martin for the architectural principles

---

<div align="center">

**Made with ❤️ using Kotlin and Jetpack Compose**

</div>
