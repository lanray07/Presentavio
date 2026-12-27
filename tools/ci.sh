#!/bin/sh
set -eu
python3 tools/bootstrap.py
python3 tools/check_catalog.py
python3 tools/check_migrations.py
python3 tools/test_native_check.py
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease
python3 tools/native_check.py app/build/outputs/apk/release/app-release-unsigned.apk
"$ANDROID_HOME/build-tools/36.0.0/zipalign" -c -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk
./gradlew --no-daemon -Plegacy32=true :app:assembleRelease
python3 tools/check_profile.py
python3 tools/native_check.py --legacy32 app/build/legacy32/outputs/apk/release/app-release-unsigned.apk
