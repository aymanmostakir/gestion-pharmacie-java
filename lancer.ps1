$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$compiler = Get-Command javac.exe -ErrorAction SilentlyContinue
if ($compiler) {
    $bin = Split-Path $compiler.Source
} else {
    $bin = (Get-ChildItem "$HOME\.vscode\extensions\redhat.java-*\jre\*\bin\javac.exe" | Select-Object -Last 1).DirectoryName
}
if (!$bin) { throw "Installez un JDK 17 ou plus recent." }
& "$bin\javac.exe" -encoding UTF-8 -d out (Get-ChildItem src/*.java).FullName
if ($LASTEXITCODE -ne 0) { throw "Compilation impossible" }
& ./localdb/bin/pg_ctl.exe -D localdb/cluster status | Out-Null
if ($LASTEXITCODE -ne 0) { & ./localdb/bin/pg_ctl.exe -D localdb/cluster -l localdb/serveur.log start }
& "$bin\java.exe" -cp "out;lib/*" Main


