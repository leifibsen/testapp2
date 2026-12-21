# NFC-værktøj

Enkel native Android-app med dansk menu til at læse og slette data på NFC-mærker.

## Brug

1. Installer APK-filen på en Android-telefon med NFC.
2. Åbn appen og vælg fanen **Læsning** eller **Sletning**.
3. Hold en NFC-brik mod telefonen. Den valgte fane bestemmer, om brikken læses eller slettes. URL’er åbnes ikke automatisk.
4. Ved sletning vises en bekræftelsesdialog. Brikken slettes først, når **Slet** vælges.

Der er ingen knapper i fanerne. Den fælles hændelseslog vises i bunden på begge faner med dato, tid, OK/fejl-status, NFC hex ID og URL (eller `ingen`). Kun de 10 nyeste hændelser vises. Der afspilles en OK- eller fejllyd.

Sletning virker kun på skrivbare NDEF-mærker. Appen kan ikke omgå skrivebeskyttelse eller formatere alle typer NFC-brikker.

## Byg og verificer

Kræver JDK 17 og Android SDK 35.

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
```

Den installerbare debug-APK ligger i `app/build/outputs/apk/debug/app-debug.apk`. Byggeartefakter committes ikke.

GitHub Actions bygger samme APK og uploader den som artifactet `nfc-laaser-apk`.
