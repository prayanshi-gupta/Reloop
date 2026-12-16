$srcDir = 'c:\Users\praya\OneDrive\Desktop\reel 2\reel 1\reel\src'
$files = @()
Get-ChildItem -Recurse $srcDir -Filter *.java | ForEach-Object { $files += $_.FullName }
& javac -d out -cp "lib/*" $files
if ($LASTEXITCODE -eq 0) { Write-Host "BUILD SUCCESS" } else { Write-Host "BUILD FAILED"; exit $LASTEXITCODE }
