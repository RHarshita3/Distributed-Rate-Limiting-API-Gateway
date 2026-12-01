@echo off
setlocal
cd /d "%~dp0"
call mvn -q clean test package
if errorlevel 1 (
  echo Build or tests failed. Check the Maven output above.
  exit /b 1
)
echo Build and tests completed successfully. Open five terminals and run:
echo java -cp target/classes com.ratelimiter.Main coordinator
echo java -cp target/classes com.ratelimiter.Main backend --delay=120
echo java -cp target/classes com.ratelimiter.Main gateway --port=8080
echo java -cp target/classes com.ratelimiter.Main gateway --port=8082
echo java -cp target/classes com.ratelimiter.Main dashboard
endlocal