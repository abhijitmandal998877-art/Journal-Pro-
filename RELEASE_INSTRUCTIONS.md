# Journal Pro - Production Release Build Guide

Congratulations! **Journal Pro** is built as a native high-performance, production-ready Android application using **Kotlin** and **Jetpack Compose** (Material 3).

This guide walks you through **Firebase Configuration**, **Offline Sandbox Testing**, and compiling the **Release Build APK** ready for direct installation or GitHub upload.

---

## 1. Firebase Configuration

The application is fully integrated with **Firebase Authentication (Email/Password)** and **Cloud Firestore Database**.

To link your live Firebase Database:
1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Register an Android Application with the package name: `com.dev.journalpro`.
3. Download your custom `google-services.json` file.
4. Replace the proxy placeholder at `/app/google-services.json` in this project explorer with your downloaded file.
5. In your Firebase Firestore, enable **Cloud Firestore** and start in test mode or define structured security rules to authorize authenticated owners:
   ```javascript
   rules_version = '2';
   service cloud.firestore {
     match /databases/{database}/documents {
       match /owners/{ownerId} {
         allow read, write: if request.auth != null && request.auth.uid == ownerId;
         
         match /customers/{customerId} {
           allow read, write: if request.auth != null && request.auth.uid == ownerId;
           
           match /transactions/{transactionId} {
             allow read, write: if request.auth != null && request.auth.uid == ownerId;
           }
         }
       }
     }
   }
   ```

---

## 2. Instant Sandbox Demo Mode (Active Out of Box)

We have engineered an **Instant Sandbox Demo Mode** toggle into the Register and Login screens.
- When **Sandbox Demo Mode** is ON, the application utilizes safe local-state storage for profiles, dues tracking, and calculations. **This allows immediate interaction on any device/emulator without needing any Firebase setup!**
- Switching the toggle to OFF enables the live Firebase Auth and Cloud Firestore connection.

---

## 3. How to Generate the Release Build APK

Since Android uses Gradle, you can compile the production APK effortlessly on your machine.

### Prerequisites:
Make sure you have JDK 11 or JDK 17 installed and added to your environmental variables.

### Compilation Steps:
1. **Open your terminal** in the root directory of the project.
2. **Compile the release version** by running the standard Gradle build task:
   ```bash
   gradle assembleRelease
   ```
   *Note: On Windows systems, run `gradle assembleRelease` or use the standard daemon task.*

3. Once built, the optimized, un-signed production APK will be generated at:
   `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 4. How to Generate a Signed Release APK for Google Play Store / Distribution

To sign the APK securely, configure your personal keystore signature:

### Step 1: Create a keystore (if you don't have one)
Run the following terminal command to generate a new secure upload key:
```bash
keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

### Step 2: Bind the Keystore in Gradle Environment
Rather than hardcoding credentials inside Gradle files (which poses a security risk), set these environment variables during compilation or pass them directly in the command line:

```bash
export STORE_PASSWORD="your_keystore_password"
export KEY_PASSWORD="your_key_password"
export KEYSTORE_PATH="/path/to/your/my-upload-key.jks"
```

Then build:
```bash
gradle assembleRelease
```

Alternatively, you can sign the compiled un-signed APK manually using **apksigner** (part of Android SDK Build-Tools):
```bash
apksigner sign --ks my-upload-key.jks --out app-release-signed.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

The resulting `app-release-signed.apk` (or `app-release.apk`) is fully compiled, self-contained, optimized, signed, and ready for release!
