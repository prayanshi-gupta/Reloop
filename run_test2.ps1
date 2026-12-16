javac -cp "out;lib/*" src/com/reloop/test/TestEvaluation2.java -d out
if ($LASTEXITCODE -eq 0) {
    java -cp "out;lib/*" com.reloop.test.TestEvaluation2
} else {
    Write-Host "COMPILE FAILED"
    exit $LASTEXITCODE
}
