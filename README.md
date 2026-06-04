# SwiftDrop 🚀

A highly-polished, ultra-fast, local-first Peer-to-Peer (P2P) file sharing application for Android, compiled with **Kotlin**, **Jetpack Compose**, and **Material Design 3**. It offers lightning-fast, high-speed regional file sharing, automated peer discovery, and premium interactive components!

---

## 🎨 Design Highlights & Visual Themes

- **Multiple Dynamic Eye-Candy Colorwaves**:
  - **Cyberpunk Neon**: Extreme-contrast deep slate with glowing indigo primaries, cyan secondaries, and rose accents.
  - **Cosmic Violet**: Floating deep celestial violet elements contrasted against starry black spaces.
  - **Deep Forest**: Mossy premium greens blended with rich jade and bright emerald mint indicators.
  - **Sunset Amber**: Warm volcanic terracottas highlighted by gold twilights and flare roses.
- **Oppo / Realme / OnePlus Adaptive Logo Widget**:
  - Prominent high-fidelity pulsing header branding.
  - Expands smoothly on tactile click to display connected network info and instant P2P Hub state.
- **Glassmorphic Breathing Visualizers**: High-speed network flows represented by fluid concentric breathing canvas waves syncing with state managers.

---

## 🛠️ Build Status & GitHub CI/CD

This repository is equipped with a fully-configured **Android GitHub Actions CI/CD pipeline** (`.github/workflows/android.yml`) out-of-the-box:

- Automatically checks out your repository branches.
- Pins and provisions a matching **JDK 21** target environment.
- Programmatically self-signs and self-generates appropriate local keystore dependencies if ignored on git pushes.
- Gracefully compiles and runs unit test validations, then uploads the successfully generated `.apk` wrapper debug build directly to your actions pipeline!

---

## 🚀 Standard Commands

### Local Build (Terminal)
To build the debug application locally from the terminal root, run:
```bash
./gradlew assembleDebug
```

### Run Local Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Run Roborazzi Screenshot Verifications
```bash
./gradlew verifyRoborazziDebug
```
