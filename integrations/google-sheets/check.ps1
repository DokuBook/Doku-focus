param([Parameter(Mandatory=$true)][string]$Url)
$ErrorActionPreference='Stop'
if ($Url -notmatch '^https://script\.google\.com/macros/s/[a-zA-Z0-9_-]+/exec$') {throw 'Expected a Google Apps Script /exec URL.'}
$health = Invoke-RestMethod -Uri ($Url+'?mode=health') -MaximumRedirection 4 -TimeoutSec 30
if ($health.ok -ne $true -or $health.version -ne 1) {throw 'GET failed. Check deployment and anonymous access.'}
Write-Host "GET OK. Active ads: $($health.active)"
# ContentService returns a redirect to a one-time URL. curl follows with GET.
$result = '{"probe":true}' | ForEach-Object {
  $temp=[IO.Path]::GetTempFileName()
  try {
    [IO.File]::WriteAllText($temp,$_ ,[Text.Encoding]::ASCII)
    curl.exe --silent --show-error --fail --location --max-redirs 4 --max-time 30 --proto-redir '=https' -H 'Content-Type: text/plain' --data-binary "@$temp" $Url
    if($LASTEXITCODE -ne 0){throw 'POST failed'}
  } finally {Remove-Item -LiteralPath $temp -Force}
}
$answer = ($result -join "`n") | ConvertFrom-Json
if ($answer.ok -ne $true -or $answer.probe -ne $true -or $answer.stored -ne $false){throw 'Unexpected response.'}
Write-Host 'POST OK. No impressions recorded.'
