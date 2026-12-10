@echo off
chcp 65001 >nul
if not exist out mkdir out
if not exist out\test mkdir out\test

echo [1/4] Compiling Production Sources (including Servlets and Filter)...
javac -encoding UTF-8 -d out -cp "lib/mysql-connector-j-8.3.0.jar;lib/servlet-api.jar;src/main/java" src/main/java/com/auraprive/exception/*.java src/main/java/com/auraprive/model/*.java src/main/java/com/auraprive/service/*.java src/main/java/com/auraprive/dao/*.java src/main/java/com/auraprive/servlet/*.java src/main/java/com/auraprive/*.java
if %errorlevel% neq 0 (
    echo [BUILD FAILED] Check production compilation errors above.
    pause
    exit /b %errorlevel%
)

echo [2/4] Compiling JUnit 5 Test Suite (Domain, DAO, Escrow, Servlets and Filter)...
javac -encoding UTF-8 -d out/test -cp "out;lib/mysql-connector-j-8.3.0.jar;lib/servlet-api.jar;lib/junit-platform-console-standalone-1.10.2.jar" src/test/java/com/auraprive/*.java src/test/java/com/auraprive/servlet/*.java
if %errorlevel% neq 0 (
    echo [TEST BUILD FAILED] Check test compilation errors above.
    pause
    exit /b %errorlevel%
)

echo [3/4] Running Automated JUnit 5 Suite (30 Tests)...
java -jar lib/junit-platform-console-standalone-1.10.2.jar execute --class-path "out;out/test;lib/mysql-connector-j-8.3.0.jar;lib/servlet-api.jar" --scan-class-path
if %errorlevel% neq 0 (
    echo [JUNIT FAILED] One or more JUnit 5 assertions failed.
    pause
    exit /b %errorlevel%
)

echo [4/4] Launching Review 2 System Verification and Web Portal...
java -cp "lib/mysql-connector-j-8.3.0.jar;lib/servlet-api.jar;out" com.auraprive.SystemVerification
pause