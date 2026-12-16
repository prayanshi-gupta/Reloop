javac -cp "out;lib/*" src/com/reloop/test/TestEvaluation1.java -d out
if ($LASTEXITCODE -eq 0) {
    java -cp "out;lib/*" com.reloop.test.TestEvaluation1
} else {
    Write-Host "COMPILE FAILED"
    exit $LASTEXITCODE
}
