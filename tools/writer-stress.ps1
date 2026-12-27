$ErrorActionPreference='Stop'
. ./env.ps1
$runtime = Get-ChildItem "$HOME/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.1.20/*/kotlin-stdlib-2.1.20.jar" | Select-Object -First 1
if (!$runtime -or !(Test-Path app/build/tmp/kotlin-classes/debug/com/presentavio/SessionWriter.class)){throw 'Build the debug app first'}
java -Xmx96m "-Djava.io.tmpdir=$env:TEMP" -cp "app/build/tmp/kotlin-classes/debug;$($runtime.FullName)" tools/WriterStress.java
if($LASTEXITCODE){throw 'Writer stress failed'}
