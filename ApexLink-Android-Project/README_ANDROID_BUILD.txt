ApexLink Racing — Android Native App Project (Kotlin + 100Hz Gyroscope)
======================================================================

Three ways to get ApexLink on any Android phone:

OPTION A: Instant Zero-APK App (Fastest — 10 Seconds, Same Wi-Fi)
1. Run ApexLinkPC.exe (or INSTALL_AND_RUN.bat) on your Windows PC.
2. Connect your Android phone to the SAME Wi-Fi router.
3. Open Chrome on Android and go to http://<PC_LOCAL_IP>:8765
4. Tap Chrome menu -> "Add to Home screen" / "Install app".
   It installs directly onto the phone home screen in fullscreen!

OPTION B: Build Installable .APK Free in Cloud (No Android Studio Needed!)
1. Create a free repository on github.com and upload all files from this
   extracted folder (including the hidden .github folder!).
2. Open the "Actions" tab in your GitHub repository.
3. Click "Build ApexLink APK" -> "Run workflow".
4. After ~2 minutes, download "ApexLinkRacing-APK" zip -> extract
   app-debug.apk and share/install it on any Android phone!

OPTION C: Build .APK Locally in Android Studio
1. Extract this zip folder and open it in Android Studio (Hedgehog / Koala+).
2. Wait for Gradle sync to finish.
3. Click Build -> Build Bundle(s) / APK(s) -> Build APK(s).
4. Share app/build/outputs/apk/debug/app-debug.apk to any Android phone.
