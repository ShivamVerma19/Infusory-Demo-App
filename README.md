<div align="center">

# 🧊 3D Model Viewer

**Load, move, resize and explore up to five 3D models on one screen**

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Filament](https://img.shields.io/badge/3D-Filament-orange)
![Min SDK](https://img.shields.io/badge/minSdk-24-3DDC84?logo=android&logoColor=white)

</div>

## 📸 Screenshots

| Mode: UI | Mode: 3D |
|:---:|:---:|
| <img src="docs/images/mode-ui.jpeg" width="260" alt="UI mode"> | <img src="docs/images/mode-3d.jpeg" width="260" alt="3D mode"> |

| Mode: UI, labels on | Mode: 3D, labels on |
|:---:|:---:|
| <img src="docs/images/ui-labels.jpeg" width="260" alt="UI mode with labels"> | <img src="docs/images/3d-labels.jpeg" width="260" alt="3D mode with labels"> |

<div align="center">
<b>Five models at once</b><br>
<img src="docs/images/five-models.jpeg" width="300" alt="Five models loaded">
</div>

## ✨ Features

| Gesture | Mode: UI | Mode: 3D |
|---|---|---|
| One-finger drag | Moves the container | Rotates the model |
| Two-finger pinch | Resizes the container | Zooms the model |

- **Add model:** choose from five bundled `.glb` files, with up to five on screen.
- **LBL:** shows part labels from each node’s `extras.prop`, with connector lines.
- **X:** removes the model and frees its resources.

## 🚀 Run it

1. Clone the repository and open it in Android Studio.
2. Check that the models are in `app/src/main/assets/models/Test_Models/`.
3. Run on a device with Android 7.0 (API 24) or newer.

## 🏗️ How it works

| File | Role |
|---|---|
| `MainActivity` | The single activity, 3D surface and Add button |
| `ui.kt` | Containers, gestures, buttons and labels |
| `ModelStage.kt` | Shared Filament engine, loading, rendering and cleanup |
| `MainViewModel` / `ModelInstance` | State of each container |

**Why Filament?** It is a lightweight renderer built for mobile, with glTF support. Using it directly lets all models share one engine.

## ⚡ Performance decisions

- One engine and one `SurfaceView`, with a separate viewport for each model.
- Frames are drawn only when something changes or a model is animating.
- Anti-aliasing and shadows are turned off.
- Source model data is released after loading.

**Trade-off:** less smooth edges and no shadows, in exchange for lower GPU load.

## ⚠️ Known limitations

- Models load on the main thread, so the screen may pause briefly.
- Where containers overlap, labels of the lower one can show through.
- Labels on nearby parts can overlap.
- Containers stay within the screen, and the app is portrait only.
- Only the first animation in a file is played.

## 🔮 With more time

- Load models in the background.
- Arrange labels so they don’t collide.
- Simplify heavy models and compress their textures.

## 📱 Tested on

| Device | RAM | Memory use |
|---|---|---|
| Google Pixel 8a | 8 GB | 49.35 MB |
| Aurora | 2 GB | 31.23 MB |
