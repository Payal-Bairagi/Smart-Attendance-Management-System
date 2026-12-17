#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")"
echo "Starting Attendly at http://localhost:8083/"
exec java -jar smart-attendance.jar
