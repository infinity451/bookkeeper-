@echo off
rem ============================================================
rem  Bookkeeper website - server port configuration
rem  (This file is plain ASCII on purpose: keep it ASCII so it
rem   works on every Windows codepage. Chinese notes: see README.)
rem
rem  HOW TO CHANGE THE PORT
rem    1. edit the "set PORT=..." line below
rem    2. save this file
rem    3. run start-server.bat again
rem  No other file needs to be modified.
rem
rem  NOTES
rem    * 8080 is often reserved by Windows (Hyper-V / WSL) and fails
rem      with WinError 10013 - prefer 8000 / 8899 / 9000.
rem    * Any free port between 1024 and 65535 works.
rem    * Deployment copy: keep this config folder together with
rem      start-server.bat, or start-server.bat will refuse to run.
rem ============================================================

set PORT=8000
