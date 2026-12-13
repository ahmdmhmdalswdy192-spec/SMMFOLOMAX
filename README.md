# SMMFOLOMAX — MaxCode Studio

MaxCode Studio is an Android app for saving GitHub repositories, dispatching
their `build-android.yml` workflow, tracking the latest workflow run, and
downloading/installing the generated debug APK.

## Requirements

- Android Studio or an Android IDE with Gradle support
- JDK 17
- Android SDK 35
- A GitHub personal access token with repository read access and workflow
  dispatch permissions (`Actions: read/write`, `Contents: read` for fine-grained
  tokens)

## Build the app

Open this directory as a Gradle project and build the `app` debug variant.
The project uses Android Gradle Plugin 8.7.3 and Gradle 8.9.

## Build a managed repository

The target repository must contain `.github/workflows/build-android.yml` and an
Android Gradle project with an `app` module. The workflow discovers Gradle
settings files at the repository root or in a single subdirectory. If multiple
subprojects have settings files and none is at the root, it reports an error
instead of guessing.

The app stores the token using AndroidX EncryptedSharedPreferences. APKs are
downloaded to the app's private cache and exposed to the package installer
through FileProvider.
