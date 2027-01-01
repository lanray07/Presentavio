#!/bin/sh
set -eu
check_build() {
    log=$(mktemp)
    if ! ./gradlew --no-daemon --console=plain "$@" >"$log" 2>&1; then
        cat "$log"
        rm -f "$log"
        return 1
    fi
    cat "$log"
    python3 tools/check_sdk_warnings.py "$log"
    rm -f "$log"
}
python3 tools/bootstrap.py
python3 tools/check_catalog.py
python3 tools/test_catalog.py
python3 tools/test_reader_percentiles.py
python3 tools/amazon_forms.py --check
python3 tools/test_amazon_forms.py
python3 tools/check_migrations.py
python3 tools/test_native_check.py
python3 tools/test_apk.py
python3 tools/test_release_checks.py
python3 tools/test_recording_evidence.py
check_build :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:assembleRelease :app:lintRelease
python3 tools/native_check.py app/build/outputs/apk/release/app-release-unsigned.apk
python3 tools/check_apk.py app/build/outputs/apk/release/app-release-unsigned.apk
"$ANDROID_HOME/build-tools/36.0.0/zipalign" -c -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk
check_build -Plegacy32=true :app:assembleRelease :app:lintRelease
python3 tools/check_lint.py app/build/reports/lint-results-release.xml app/build/legacy32/reports/lint-results-release.xml
python3 tools/check_profile.py
python3 tools/native_check.py --legacy32 app/build/legacy32/outputs/apk/release/app-release-unsigned.apk
python3 tools/check_apk.py --legacy32 app/build/legacy32/outputs/apk/release/app-release-unsigned.apk
