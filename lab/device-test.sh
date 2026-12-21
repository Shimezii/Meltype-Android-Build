#!/usr/bin/env bash
set -eu
trap 'timeout 10 adb logcat -d -s AndroidRuntime:E libc:F LabTestKey:I | tail -100 || true' ERR
python3 lab/smoke.py
