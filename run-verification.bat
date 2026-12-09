@echo off
chcp 65001 >nul
if not exist out mkdir out
javac -encoding UTF-8 -d out -cp "lib/mysql-connector-j-8.3.0.jar;src/main/java" src/main/java/com/auraprive/exception/*.java src/main/java/com/auraprive/model/*.java src/main/java/com/auraprive/service/*.java src/main/java/com/auraprive/dao/*.java src/main/java/com/auraprive/*.java
if %errorlevel% neq 0 (
    echo [BUILD FAILED] Check compilation errors above.
    pause
    exit /b %errorlevel%
)
java -cp "lib/mysql-connector-j-8.3.0.jar;out" com.auraprive.UnitTestSuite
if %errorlevel% neq 0 (
    echo [UNIT TESTS FAILED] Fix failing assertions above.
    pause
    exit /b %errorlevel%
)
java -cp "lib/mysql-connector-j-8.3.0.jar;out" com.auraprive.EscrowAuditTest
if %errorlevel% neq 0 (
    echo [ESCROW AUDIT FAILED] Fix escrow audit failure above.
    pause
    exit /b %errorlevel%
)
java -cp "lib/mysql-connector-j-8.3.0.jar;out" com.auraprive.SystemVerification
pause