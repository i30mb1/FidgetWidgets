#!/bin/sh
# the whole export: render (headless Edge, GPU), matte, write export/ + meta, checks
cd "$(dirname "$0")/.."
python tools/run.py "job=export&ss=2" --timeout 600 2>&1 | grep -v "X4000" | grep -v "runs off" | grep -v "separate parts"
python tools/build.py --ss 2 > /dev/null && python tools/checks.py
