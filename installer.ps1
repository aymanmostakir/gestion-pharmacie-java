$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
New-Item -ItemType Directory -Force lib,localdb | Out-Null
function Get-PackageHash($file) {
    $stream=[IO.File]::OpenRead((Resolve-Path $file).Path)
    $sha=[Security.Cryptography.SHA256]::Create()
    try { return [BitConverter]::ToString($sha.ComputeHash($stream)).Replace('-','') }
    finally { $stream.Dispose(); $sha.Dispose() }
}
function Get-VerifiedPackage($path, $destination, $hash) {
    if ((Test-Path $destination) -and (Get-PackageHash $destination) -eq $hash) { return }
    if ($path -notlike 'https://*') { $path="https://repo.maven.apache.org/maven2/$path" }
    Write-Host "Telechargement de $destination..."
    curl.exe --fail --location --retry 2 --output "$destination.part" $path
    if ($LASTEXITCODE -or (Get-PackageHash "$destination.part") -ne $hash) { throw "Telechargement invalide : $destination" }
    Move-Item -LiteralPath "$destination.part" -Destination $destination -Force
}
$compiler=Get-Command javac.exe -ErrorAction SilentlyContinue
$candidats=@("$env:JAVA_HOME\bin\javac.exe", $compiler.Source, "$PSScriptRoot\localdb\jdk\*\bin\javac.exe", "$HOME\.vscode\extensions\redhat.java-*\jre\*\bin\javac.exe")
$bin=$null
foreach($motif in $candidats){
    if(!$motif){continue}
    foreach($f in (Get-ChildItem $motif -ErrorAction SilentlyContinue)){
        $version = & $f.FullName -version
        if ($version -match 'javac (\d+)' -and [int]$Matches[1] -ge 17) { $bin=$f.DirectoryName; break }
    }
    if($bin){break}
}
if (!$bin) {
    $jdk=Invoke-RestMethod 'https://api.adoptium.net/v3/assets/latest/21/hotspot?architecture=x64&image_type=jdk&os=windows&vendor=eclipse'
    $pkg=$jdk[0].binary.package
    Get-VerifiedPackage $pkg.link localdb/jdk.zip $pkg.checksum
    New-Item -ItemType Directory -Force localdb/jdk | Out-Null
    tar.exe -xf localdb/jdk.zip -C localdb/jdk
    if($LASTEXITCODE){throw "Extraction Java impossible"}
    $bin=(Get-ChildItem 'localdb/jdk/*/bin/javac.exe' | Select-Object -First 1).DirectoryName
}
if (!(Test-Path lib/postgresql.jar)) {
Get-VerifiedPackage 'org/postgresql/postgresql/42.7.15/postgresql-42.7.15.jar' lib/postgresql.jar '9776FCA62DFC84F312D5C1AFF9791F6F3CF56D518A8ECA4A3A8DCA7A95EF8881'
}
if (!(Test-Path localdb/bin/pg_ctl.exe)) {
Get-VerifiedPackage 'io/zonky/test/postgres/embedded-postgres-binaries-windows-amd64/18.7.0/embedded-postgres-binaries-windows-amd64-18.7.0.jar' localdb/pg.jar '789D0261833F6C1FC9EA9E0A882BA5EF5D49366144516A44ED6FD7461D08C3F8'
    Get-VerifiedPackage 'org/tukaani/xz/1.10/xz-1.10.jar' localdb/xz.jar '95C63C1A55B22DD6453890A419CC1A640F790BBF7D8AE82DB1E30AEFEFB08888'
    & "$bin/java.exe" -cp localdb/xz.jar tools/Extraire.java
    if($LASTEXITCODE){throw "Decompression PostgreSQL impossible"}
    tar.exe -xf localdb/pg.tar -C localdb
    if($LASTEXITCODE){throw "Extraction PostgreSQL impossible"}
    Remove-Item -LiteralPath localdb/pg.tar
}
if (!(Test-Path localdb/cluster/PG_VERSION)) {
foreach ($nom in 'admin','app') {
    if (!(Test-Path "localdb/$nom")) { [guid]::NewGuid().ToString('N') | Set-Content "localdb/$nom" -Encoding ascii }
}
& ./localdb/bin/initdb.exe -D localdb/cluster -U postgres --pwfile=localdb/admin -A scram-sha-256 --locale=C -E UTF8
if ($LASTEXITCODE) { throw "Initialisation impossible" }
Add-Content localdb/cluster/postgresql.conf "`nport=55432`nlisten_addresses='127.0.0.1'" -Encoding ascii
}

