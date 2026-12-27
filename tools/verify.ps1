. ./env.ps1
$ErrorActionPreference='Stop'
$env:ANDROID_SERIAL='emulator-5590'
& $gradle --offline :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest --continue *> deliverables/android/verify.log
if($LASTEXITCODE){exit 1}
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class 'com.presentavio.StudioTest#navigation,com.presentavio.StudioTest#recordsAndAudio' com.presentavio.studio.test/androidx.test.runner.AndroidJUnitRunner *> deliverables/android/device-tests.log
