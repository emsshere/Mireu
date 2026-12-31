#!/usr/bin/env bash
# Run from a checkout with Bash and JDK 17+ (including Termux).
set -euo pipefail
cd "$(dirname "$0")/.."
classes=$(mktemp -d)
trap 'rm -rf "$classes"' EXIT
sources=src/main/java/app/presence
suites=(Checks ExperienceChecks RpcChecks StremioChecks YouTubeChecks WindowChecks)
compiler=(javac)
if ! command -v javac >/dev/null; then
    compiler=(java -m jdk.compiler/com.sun.tools.javac.Main)
fi
tests=()
for suite in "${suites[@]}"; do tests+=("tests/$suite.java"); done
"${compiler[@]}" -encoding UTF-8 -d "$classes" \
    "$sources"/{BrowseState,Delivery,ExperienceEvents,Policy,RpcProfile,StremioEpisode,VideoCandidates,WindowLayout,YouTube}.java \
    "${tests[@]}"
for suite in "${suites[@]}"; do
    java -ea -cp "$classes" "app.presence.$suite"
done
if command -v python3 >/dev/null; then
    python3 tests/RobloxHelperChecks.py
else
    echo "Python 3 unavailable. Skipped Roblox helper check."
fi
