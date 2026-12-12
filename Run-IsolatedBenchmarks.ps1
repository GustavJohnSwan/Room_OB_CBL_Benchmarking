# Run from Windows PowerShell. This script does not edit your Kotlin files.
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('Pilot', 'Production')]
    [string]$Mode,
    [string]$ProjectPath = 'C:\Users\Admin\AndroidStudioProjects\Room_OB_CBL_Benchmarking',
    [string]$SdkPath = "$env:LOCALAPPDATA\Android\Sdk",
    [ValidatePattern('^[A-Za-z0-9_.-]+$')]
    [string]$AvdName = 'Pixel_3a_API_34_extension_level_7_x86_64',
    [ValidateSet('Room', 'ObjectBox', 'CouchbaseLite')]
    [string[]]$Databases = @('Room', 'ObjectBox', 'CouchbaseLite'),
    [ValidateRange(30, 1800)][int]$SettleSeconds = 120,
    [ValidateRange(1, 24)][int]$MaxHoursPerDatabase = 6
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$Mode = if ($Mode -ieq 'Pilot') { 'Pilot' } else { 'Production' }
$Databases = @($Databases | ForEach-Object {
    switch ($_.ToLowerInvariant()) {
        'room' { 'Room' }
        'objectbox' { 'ObjectBox' }
        'couchbaselite' { 'CouchbaseLite' }
    }
})
$adb = Join-Path $SdkPath 'platform-tools\adb.exe'
$emulator = Join-Path $SdkPath 'emulator\emulator.exe'
$gradle = Join-Path $ProjectPath 'gradlew.bat'
$serial = 'emulator-5554'
$package = 'com.bignerdranch.android.room_ob_cbl_benchmarking'
$testClass = "$package.BenchmarkTest"
$testComponent = "$package.test/androidx.test.runner.AndroidJUnitRunner"
$remoteDir = "/storage/emulated/0/Android/data/$package/files/benchmark_results"
$testDir = Join-Path $ProjectPath 'app\src\androidTest\java\com\bignerdranch\android\room_ob_cbl_benchmarking'
$appApk = Join-Path $ProjectPath 'app\build\outputs\apk\benchmark\app-benchmark.apk'
$testApk = Join-Path $ProjectPath 'app\build\outputs\apk\androidTest\benchmark\app-benchmark-androidTest.apk'

foreach ($path in @($adb, $emulator, $gradle)) {
    if (-not (Test-Path -LiteralPath $path)) { throw "Missing file: $path" }
}
if (@($Databases | Select-Object -Unique).Count -ne $Databases.Count) {
    throw 'Database list contains duplicates.'
}

# Refuse to run until the argument-based Kotlin changes have been made.
$testSource = Get-Content -LiteralPath (Join-Path $testDir 'BenchmarkTest.kt') -Raw
if (-not $testSource.Contains('getString("database")') -or
    -not $testSource.Contains('getString("benchmarkMode")')) {
    throw 'First update BenchmarkTest.kt using the supplied instructions.'
}
foreach ($runner in @('Room_BenchmarkRunner.kt', 'ObjectBox_BenchmarkRunner_1.kt', 'CouchbaseLite_BenchmarkRunner_1.kt')) {
    $source = Get-Content -LiteralPath (Join-Path $testDir $runner) -Raw
    if (-not $source.Contains('getString("benchmarkMode")')) {
        throw "First replace the isProduction declaration in $runner using the supplied instructions."
    }
}

function Invoke-Device {
    param([string[]]$Command)
    $result = & $adb -s $serial @Command 2>&1
    if ($LASTEXITCODE -ne 0) { throw "ADB failed: $Command`n$($result -join "`n")" }
    return ($result -join "`n").Trim()
}

function Get-RemoteFiles {
    $listing = Invoke-Device -Command @('shell', "if [ -d '$remoteDir' ]; then ls -1 '$remoteDir'; fi")
    if ($listing) { $listing -split '\r?\n' | ForEach-Object { $_.Trim() } | Where-Object { $_ -like '*.tsv' } }
}

function Export-NewFiles {
    param([string]$Destination, [string[]]$Before)
    $new = @(Get-RemoteFiles | Where-Object { $Before -notcontains $_ })
    foreach ($file in $new) {
        if ($file -notmatch '^[A-Za-z0-9_.-]+\.tsv$') { throw "Unexpected filename: $file" }
        $local = Join-Path $Destination $file
        if (-not (Test-Path -LiteralPath $local)) {
            Invoke-Device -Command @('pull', "$remoteDir/$file", $local) | Out-Null
        }
    }
    return $new
}

function Stop-OwnedEmulator {
    & $adb -s $serial emu kill 2>&1 | Out-Null
    $limit = (Get-Date).AddSeconds(120)
    do {
        Start-Sleep -Seconds 2
        $devices = (& $adb devices) -join "`n"
        if ($devices -notmatch '(?m)^emulator-5554\s') {
            # Allow the emulator to release its AVD lock before restarting.
            Start-Sleep -Seconds 10
            return
        }
    } while ((Get-Date) -lt $limit)
    throw 'Emulator did not shut down within two minutes. Batch stopped.'
}

& $adb start-server
if ($LASTEXITCODE -ne 0) { throw 'Could not start ADB.' }
$devices = (& $adb devices) -join "`n"
if ($devices -match '(?m)^\S+\s+(device|offline|unauthorized)\s*$') {
    throw 'Close running emulators and disconnect other Android devices before starting this batch.'
}

$batch = Join-Path $ProjectPath ("benchmark_results\Isolated_{0}_{1}" -f $Mode, (Get-Date -Format 'yyyy-MM-dd_HH-mm-ss'))
New-Item -ItemType Directory -Path $batch | Out-Null
@{
    mode = $Mode; avd = $AvdName; databases = $Databases
    settleSeconds = $SettleSeconds; project = $ProjectPath
    started = (Get-Date).ToString('o'); coldBoot = $true
} | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $batch 'batch.json') -Encoding UTF8

# Prevent automatic system sleep while this PowerShell process runs.
if (-not ('BenchmarkSleepGuard' -as [type])) {
    Add-Type @'
using System.Runtime.InteropServices;
public static class BenchmarkSleepGuard {
    [DllImport("kernel32.dll")]
    public static extern uint SetThreadExecutionState(uint flags);
}
'@
}
$sleepResult = [BenchmarkSleepGuard]::SetThreadExecutionState([uint32]2147483649)
if ($sleepResult -eq 0) { throw 'Could not prevent automatic sleep. Batch not started.' }

Push-Location $ProjectPath
try {
    Write-Host 'Building the benchmark application and test APKs once...'
    $ErrorActionPreference = 'Continue'
    try {
        & $gradle ':app:assembleBenchmark' ':app:assembleBenchmarkAndroidTest' '--console=plain' 2>&1 |
            Tee-Object -FilePath (Join-Path $batch 'build.log')
        $buildCode = $LASTEXITCODE
    } finally { $ErrorActionPreference = 'Stop' }
    if ($buildCode -ne 0) { throw "Build failed. See $batch\build.log" }
    foreach ($path in @($appApk, $testApk)) {
        if (-not (Test-Path -LiteralPath $path)) { throw "Build did not create $path" }
    }
    Get-FileHash -LiteralPath $appApk, $testApk -Algorithm SHA256 |
        Export-Csv -LiteralPath (Join-Path $batch 'apk-hashes.csv') -NoTypeInformation

    foreach ($db in $Databases) {
        $session = Join-Path $batch $db
        New-Item -ItemType Directory -Path $session | Out-Null
        $owned = $false
        $baselineReady = $false
        $before = @()
        $testProcess = $null
        try {
            Write-Host "`n[$db] Cold-booting $AvdName..."
            $emuProcess = Start-Process -FilePath $emulator -ArgumentList @(
                '-avd', $AvdName, '-port', '5554', '-no-snapshot-load', '-no-snapshot-save'
            ) -WindowStyle Hidden -PassThru `
              -RedirectStandardOutput (Join-Path $session 'emulator.stdout.log') `
              -RedirectStandardError (Join-Path $session 'emulator.stderr.log')
            $owned = $true
            $bootLimit = (Get-Date).AddMinutes(10)
            $booted = $false
            do {
                Start-Sleep -Seconds 5
                $devices = (& $adb devices) -join "`n"
                if ($devices -match '(?m)^emulator-5554\s+device\s*$') {
                    $boot = Invoke-Device -Command @('shell', 'getprop', 'sys.boot_completed')
                    if ($boot -eq '1') { $booted = $true; break }
                }
            } while ((Get-Date) -lt $bootLimit)
            if (-not $booted) { throw 'Android did not finish booting within ten minutes.' }
            $actualAvd = Invoke-Device -Command @('emu', 'avd', 'name')
            if (($actualAvd -split '\r?\n')[0] -ne $AvdName) { throw 'Unexpected emulator on port 5554.' }

            Write-Host "[$db] Installing the same benchmark APKs..."
            Invoke-Device -Command @('install', '-r', '-t', $appApk) | Out-Null
            Invoke-Device -Command @('install', '-r', '-t', $testApk) | Out-Null
            Invoke-Device -Command @('shell', 'am', 'force-stop', $package) | Out-Null
            Invoke-Device -Command @('shell', 'input', 'keyevent', '82') | Out-Null
            $before = @(Get-RemoteFiles)
            $baselineReady = $true
            Write-Host "[$db] Settling for $SettleSeconds seconds..."
            Start-Sleep -Seconds $SettleSeconds

            $started = Get-Date
            $stdout = Join-Path $session 'instrumentation.log'
            $stderr = Join-Path $session 'instrumentation.stderr.log'
            Write-Host "[$db] Starting $Mode at $started. Output: $stdout"
            $testProcess = Start-Process -FilePath $adb -ArgumentList @(
                '-s', $serial, 'shell', 'am', 'instrument', '-w', '-r',
                '-e', 'class', $testClass, '-e', 'database', $db,
                '-e', 'benchmarkMode', $Mode, $testComponent
            ) -WindowStyle Hidden -PassThru -RedirectStandardOutput $stdout -RedirectStandardError $stderr
            $deadline = $started.AddHours($MaxHoursPerDatabase)
            while (-not $testProcess.WaitForExit(10000)) {
                Write-Progress -Activity "$db $Mode" -Status ("Elapsed: {0:hh\:mm\:ss}" -f ((Get-Date) - $started))
                if ((Get-Date) -gt $deadline) {
                    Invoke-Device -Command @('shell', 'am', 'force-stop', $package) | Out-Null
                    Stop-Process -Id $testProcess.Id -ErrorAction SilentlyContinue
                    throw "Benchmark exceeded $MaxHoursPerDatabase hours."
                }
            }
            $testProcess.WaitForExit()
            Write-Progress -Activity "$db $Mode" -Completed
            $finished = Get-Date
            $new = @(Export-NewFiles -Destination $session -Before $before)
            $log = Get-Content -LiteralPath $stdout -Raw
            if ($testProcess.ExitCode -ne 0 -or $log -notmatch 'OK\s*\(1 test\)' -or
                $log -match 'FAILURES!!!|INSTRUMENTATION_FAILED|Process crashed') {
                throw 'Instrumentation test failed or did not report one successful test.'
            }

            $pattern = '^' + [regex]::Escape($db) + '_Query([1-9]|10)_' + $Mode + '_variant([1-5])_warmup(\d+)_(\d+)\.tsv$'
            $keys = @{}
            foreach ($file in $new) {
                if ($file -notmatch $pattern) { throw "Unexpected output: $file" }
                $key = "$($Matches[1])_$($Matches[2])"
                if ($keys.ContainsKey($key)) { throw "Duplicate configuration: $key" }
                $keys[$key] = $true
                if ($Mode -eq 'Pilot' -and [int]$Matches[3] -ne 0) { throw 'Pilot output has nonzero warmup.' }
                $lines = @(Get-Content -LiteralPath (Join-Path $session $file))
                if ($lines.Count -ne 501) { throw "Expected 500 data rows: $file" }
                $header = (@('Iteration') + @(1..10 | ForEach-Object { "Rep_${_}_ns" })) -join "`t"
                if ($lines[0] -ne $header) { throw "Unexpected header: $file" }
                for ($i = 1; $i -le 500; $i++) {
                    $values = $lines[$i] -split "`t"
                    if ($values.Count -ne 11 -or $values[0] -ne [string]$i) { throw "Malformed row $i in $file" }
                    foreach ($value in $values[1..10]) {
                        if ($value -notmatch '^\d+$' -or [double]$value -le 0) { throw "Invalid timing in $file" }
                    }
                }
            }
            if ($keys.Count -ne 50) { throw "Expected 50 new result files; found $($keys.Count)." }
            @{
                database = $db; mode = $Mode; started = $started.ToString('o')
                finished = $finished.ToString('o'); seconds = ($finished - $started).TotalSeconds
                files = $new; status = 'passed'
            } | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath (Join-Path $session 'session.json') -Encoding UTF8
            Write-Host "[$db] Passed; 50 result files exported."
        } catch {
            $failure = $_
            $failure | Out-String | Set-Content -LiteralPath (Join-Path $session 'FAILED.txt')
            if ($owned) {
                try { Invoke-Device -Command @('logcat', '-d', '-v', 'threadtime') | Set-Content -LiteralPath (Join-Path $session 'failure-logcat.txt') -Encoding UTF8 } catch {}
                if ($baselineReady) {
                    try { Export-NewFiles -Destination $session -Before $before | Out-Null } catch {}
                }
            }
            throw $failure
        } finally {
            if ($owned) {
                Write-Host "[$db] Shutting down the emulator..."
                Stop-OwnedEmulator
            }
        }
    }
    # Flat TSV-only folder compatible with the Excel import macro.
    $flat = Join-Path $batch 'TSV'
    New-Item -ItemType Directory -Path $flat | Out-Null
    foreach ($db in $Databases) {
        Get-ChildItem -LiteralPath (Join-Path $batch $db) -Filter '*.tsv' |
            Copy-Item -Destination $flat
    }
    Compress-Archive -Path "$batch\*" -DestinationPath "$batch.zip"
    Write-Host "`nBATCH COMPLETE"
    Write-Host "Excel import folder: $flat"
    Write-Host "ZIP with results and logs: $batch.zip"
} finally {
    Pop-Location
    [BenchmarkSleepGuard]::SetThreadExecutionState([uint32]2147483648) | Out-Null
    Write-Host "Results/logs retained in: $batch"
}
