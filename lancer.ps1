$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
. ./installer.ps1
& "$bin/javac.exe" -encoding UTF-8 -d out (Get-ChildItem src/*.java).FullName
if ($LASTEXITCODE) { throw "Compilation impossible" }
& ./localdb/bin/pg_ctl.exe -D localdb/cluster status | Out-Null
if ($LASTEXITCODE) {
    & ./localdb/bin/pg_ctl.exe -D localdb/cluster -l localdb/serveur.log start
    if ($LASTEXITCODE) { throw "PostgreSQL indisponible. Verifiez le port 55432 et localdb/serveur.log" }
}
& "$bin/java.exe" -cp "out;lib/*" Main
exit $LASTEXITCODE
