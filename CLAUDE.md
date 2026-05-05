# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

```bash
./gradlew build              # Build debug APK
./gradlew assembleRelease    # Build release APK
./gradlew test               # Run unit tests
./gradlew connectedCheck     # Run instrumented tests
./gradlew lint                # Run lint analysis
./gradlew :app:test           # Run a specific module's tests
```

## Architecture

This is a single-module Android app using:
- **Jetpack Compose** for UI (Compose BOM 2025.02.00, Material3)
- **Hilt** for dependency injection
- **Kotlin Coroutines** for async operations
- **AndroidX libraries** with ViewModel integration

The app module lives in `app/` with source under `app/src/main/java/com/kaizm/shortstoptime/`. Entry point is `MainActivity.kt` annotated with `@AndroidEntryPoint`.

Dependency versions are centralized in `gradle/libs.versions.toml` and consumed via the version catalog.