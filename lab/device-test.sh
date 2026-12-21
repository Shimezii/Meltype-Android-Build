#!/usr/bin/env bash
set -eu
trap 'timeout 10 adb logcat -b crash -d | tail -100 || true' ERR
python3 lab/smoke.py
