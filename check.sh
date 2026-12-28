#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
out=$(mktemp -d "${TMPDIR:-/tmp}/joycon-check.XXXXXXXX")
trap 'rm -rf -- "$out"' EXIT
javac --release 11 -d "$out" core/*.java tests/*.java
java -ea -cp "$out" dev.joycon2.driver.Checks
java -ea -cp "$out" dev.joycon2.driver.PairingChecks
java -ea -cp "$out" dev.joycon2.driver.ReconnectChecks
java -ea -cp "$out" dev.joycon2.driver.EdenChecks
java -ea -cp "$out" dev.joycon2.driver.JoinChecks
java -ea -cp "$out" dev.joycon2.driver.AccessoryChecks
java -ea -cp "$out" dev.joycon2.driver.CombinedChecks
java -ea -cp "$out" dev.joycon2.driver.RumbleChecks
