# Build and (re)deploy the app to GlassFish.
# Run: powershell -ExecutionPolicy Bypass -File deploy.ps1
$ErrorActionPreference = 'Stop'
$asadmin = 'C:\Users\Asus\Documents\glassfish-8.0.5\glassfish8\bin\asadmin.bat'

Set-Location $PSScriptRoot
mvn -q -B package
if ($LASTEXITCODE -ne 0) { throw 'Build failed' }

# Start the domain if it is not running yet
$running = (& $asadmin list-domains) -match 'domain1 running'
if (-not $running) { & $asadmin start-domain domain1 }

& $asadmin deploy --force=true target\shop.war
# GlassFish caches EL bean metadata across redeploys; a restart avoids stale-class errors
& $asadmin restart-domain domain1
Write-Host 'Done: http://localhost:8080/shop/'
