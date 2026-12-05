#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
output="$(mktemp -d)"
trap 'rm -rf "$output"' EXIT
javac -encoding UTF-8 -d "$output" app/src/main/java/com/advis/console/{Command,HudMotion,PowerReading,SpeechTurn,DeckState,DeckProfile,SpeechEnvelope,BackdropPixels,CommandEntry,LocalCountdown,NextUp,ReplyViewport}.java tests/CommandTest.java
java -cp "$output" com.advis.console.CommandTest
