@echo off
setlocal
set "MVN=%~dp0apache-maven-3.9.9\bin\mvn.cmd"
if not exist "%MVN%" set "MVN=mvn"
call "%MVN%" %*
