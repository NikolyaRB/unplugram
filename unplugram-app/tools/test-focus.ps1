param([string]$JavaHome = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
if (-not $JavaHome) {
    $bundled = 'C:\Program Files\JetBrains\PyCharm 2026.2.2\jbr'
    if (Test-Path -LiteralPath "$bundled\bin\javac.exe") { $JavaHome = $bundled }
}
$javac = if ($JavaHome) { Join-Path $JavaHome 'bin\javac.exe' } else { 'javac' }
$java = if ($JavaHome) { Join-Path $JavaHome 'bin\java.exe' } else { 'java' }
$output = Join-Path $root 'focus-tests\build'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$source = Join-Path $root 'telegram-android\TMessagesProj\src\main\java\org\telegram\messenger\focus'
& $javac --release 8 -Xlint:-options -encoding UTF-8 -d $output "$source\FocusRule.java" "$source\FocusPolicy.java" "$source\FocusUsage.java" "$source\FocusAccess.java" "$source\FocusMessagePlan.java" "$source\FocusPurpose.java" "$source\FocusEntrySession.java" "$source\FocusScenario.java" "$source\FocusBudget.java" "$source\FocusVisit.java" "$source\FocusXlsx.java" (Join-Path $root 'focus-tests\FocusCoreTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed' }
& $java -cp $output FocusCoreTest
if ($LASTEXITCODE -ne 0) { throw 'Focus tests failed' }
& $javac --release 8 -encoding UTF-8 -classpath $output -d $output (Join-Path $root 'focus-tests\FocusXlsxTest.java')
if ($LASTEXITCODE -ne 0) { throw 'XLSX test compilation failed' }
& $java -cp $output FocusXlsxTest (Join-Path $root '.tooling\focus-xlsx-check\history.xlsx')
if ($LASTEXITCODE -ne 0) { throw 'XLSX tests failed' }

& $javac --release 8 -encoding UTF-8 -classpath $output -d $output (Join-Path $root 'focus-tests\FocusScenarioTest.java')
if ($LASTEXITCODE -ne 0) { throw 'Scenario test compilation failed' }
& $java -cp $output FocusScenarioTest
if ($LASTEXITCODE -ne 0) { throw 'Scenario tests failed' }
