# Windows x64, Python 3.12+ et JDK 17+
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (Test-Path localdb/cluster) { throw "Instance existante. Utilisez .\lancer.ps1" }
New-Item -ItemType Directory -Force lib,localdb | Out-Null
function Get-VerifiedPackage($path, $destination, $hash) {
    if (!(Test-Path $destination)) {
        Invoke-WebRequest "https://repo.maven.apache.org/maven2/$path" -OutFile $destination -UseBasicParsing
    }
    if ((Get-FileHash $destination).Hash -ne $hash) { throw "Verification impossible : $destination" }
}
Get-VerifiedPackage 'org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar' lib/postgresql.jar '9776FCA62DFC84F312D5C1AFF9791F6F3CF56D518A8ECA4A3A8DCA7A95EF8881'
Get-VerifiedPackage 'io/zonky/test/postgres/embedded-postgres-binaries-windows-amd64/18.7.0/embedded-postgres-binaries-windows-amd64-18.7.0.jar' localdb/pg.jar '789D0261833F6C1FC9EA9E0A882BA5EF5D49366144516A44ED6FD7461D08C3F8'
python -c "import zipfile,tarfile; z=zipfile.ZipFile('localdb/pg.jar'); t=tarfile.open(fileobj=z.open('postgres-windows-x86_64.txz'),mode='r|xz'); t.extractall('localdb',filter='data')"
if ($LASTEXITCODE) { throw "Extraction PostgreSQL impossible" }
foreach ($nom in 'admin','app') {
    if (!(Test-Path "localdb/$nom")) { [guid]::NewGuid().ToString('N') | Set-Content "localdb/$nom" -Encoding ascii }
}
& ./localdb/bin/initdb.exe -D localdb/cluster -U postgres --pwfile=localdb/admin -A scram-sha-256 --locale=C -E UTF8
if ($LASTEXITCODE) { throw "Initialisation impossible" }
Add-Content localdb/cluster/postgresql.conf "`nport=55432`nlisten_addresses='127.0.0.1'" -Encoding ascii
