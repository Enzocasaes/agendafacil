@echo off
REM Atalho para o script PowerShell (contorna a ExecutionPolicy apenas para esta execucao)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0run-performance.ps1" %*
