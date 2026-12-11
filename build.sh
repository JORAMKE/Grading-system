#!/usr/bin/env bash
# Usage: ./build.sh            build the application
#        ./build.sh test       build and run tests
set -euo pipefail
cd "$(dirname "$0")"
if [[ "${1:-}" == "test" ]]; then
  mvn test
else
  mvn -DskipTests package
fi
