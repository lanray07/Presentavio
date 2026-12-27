#!/bin/sh
set -eu
python3 tools/bootstrap.py
python3 tools/check_catalog.py
python3 tools/check_migrations.py
./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease
