# Contributing to Sora

1. Fork the repository and create a feature branch from `main`.
2. Follow Kotlin, Jetpack Compose, and Material 3 conventions. Keep files modular and under ~500 lines where practical.
3. Never commit keystores, passwords, local environment files, or copyrighted media.
4. Run unit tests before opening a pull request:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
5. Ensure version tags match `versionName` in `app/build.gradle.kts`.
