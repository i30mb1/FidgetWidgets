#!/bin/bash
# go.sh <job.json> : headless Chrome with its own profile renders the job
cd "$(dirname "$0")/.."; W="$(cygpath -w "$PWD")"; P=$((8700+RANDOM%200))
python -I render/server.py "$W" $P & S=$!
timeout ${2:-60} "/c/Program Files/Google/Chrome/Application/chrome.exe" --headless=new --use-angle=d3d11 --enable-gpu --ignore-gpu-blocklist --no-first-run --disable-background-networking --user-data-dir="$W\\render\\prof$P" "http://127.0.0.1:$P/${3:-render/render.html?job=$1}" >/dev/null 2>&1 & C=$!
for i in $(seq 1 ${2:-60}); do kill -0 $S 2>/dev/null || break; sleep 1; done
kill $C $S 2>/dev/null; sleep 1; powershell.exe -NoProfile -Command "Get-CimInstance Win32_Process -Filter \"Name='chrome.exe'\" | Where-Object { \$_.CommandLine -match 'flytrap.render.prof$P' } | ForEach-Object { Stop-Process -Id \$_.ProcessId -Force -ErrorAction SilentlyContinue }"; sleep 1; rm -rf "render/prof$P" 2>/dev/null; echo "took ${i}s"
