# NFC-værktøj

Enkel native Android-app med dansk menu til at læse og slette data på NFC-mærker.

## Brug

1. Installer APK-filen på en Android-telefon med NFC.
2. Åbn appen og hold en NFC-brik mod telefonen. Indholdet vises i appen, og URL’er åbnes ikke automatisk.
3. Vælg **Læs NFC-brik** for at læse igen eller **Slet NFC-brik** for at fjerne NDEF-data via knappen.

Hændelser logges lokalt med dato, tid og OK/fejl-status. Kun de 10 nyeste vises som separate poster med NFC hex ID og URL (eller `ingen`). Der afspilles en OK- eller fejllyd.

Sletning virker kun på skrivbare NDEF-mærker. Appen kan ikke omgå skrivebeskyttelse eller formatere alle typer NFC-brikker.

## Byg og verificer

Kræver JDK 17 og Android SDK 35.

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Den installerbare debug-APK ligger i `app/build/outputs/apk/debug/app-debug.apk`. Byggeartefakter committes ikke.

GitHub Actions bygger samme APK og uploader den som artifactet `nfc-laaser-apk`.
