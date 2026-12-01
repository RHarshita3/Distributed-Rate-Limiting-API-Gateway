#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"
mvn -q clean test package
echo "Build complete. Start each command in its own terminal:"
echo "java -cp target/classes com.ratelimiter.Main coordinator"
echo "java -cp target/classes com.ratelimiter.Main backend --delay=120"
echo "java -cp target/classes com.ratelimiter.Main gateway --port=8080"
echo "java -cp target/classes com.ratelimiter.Main gateway --port=8082"
echo "java -cp target/classes com.ratelimiter.Main dashboard"