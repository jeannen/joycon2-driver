#!/usr/bin/env bash
# Run from any directory. Supply the unmodified vendor file for an application check.
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/joycon-address.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
source_patch="$directory/joycon-address.patch"
awk '/^\+  uint8_t filter_policy = / {keep=1}
     /^   btm_send_hci_create_connection\(/ {keep=0}
     keep && /^\+/ {print substr($0,2)}' "$source_patch" > "$work/selection.inc"
if [[ $# -gt 0 ]]; then
    hash=$(shasum -a 256 "$1" | cut -d ' ' -f1)
    if [[ "$hash" != 0db49abcb7ce1b0425f592c87808017780f76009779403a85bc5286907b2e42c ]]; then
        echo 'Unexpected reference file. Check the revision in README.md.' >&2
        exit 1
    fi
    cp "$1" "$work/reference.cc"
    patch -s -F 0 -o "$work/checked.cc" "$work/reference.cc" < "$source_patch"
    awk '/^  uint8_t filter_policy = / {keep=1}
         /^  btm_send_hci_create_connection\(/ {keep=0}
         keep' "$work/checked.cc" > "$work/applied.inc"
    cmp "$work/selection.inc" "$work/applied.inc"
    echo 'Patch applies to the reference file.'
fi
"${CXX:-clang++}" -std=c++17 -Wall -Wextra -Werror -I"$work" "$directory/selection-test.cpp" -o "$work/test"
"$work/test"
