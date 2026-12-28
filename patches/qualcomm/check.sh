#!/usr/bin/env bash
# Optional argument: path to the unmodified btm_ble_bgconn.cc and its sibling sources.
set -euo pipefail
directory=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d "${TMPDIR:-/tmp}/joycon-address.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
source_patch="$directory/joycon-address.patch"
awk '/^\+  uint8_t filter_policy = / {keep=1}
     /^   btm_send_hci_create_connection\(/ {keep=0}
     keep && /^\+/ {print substr($0,2)}' "$source_patch" > "$work/selection.inc"
awk '/^\+\+\+ b\/stack\/btm\/joycon_wake.h/ {keep=1; next}
     keep && /^\+/ {print substr($0,2)}' "$source_patch" > "$work/joycon_wake.h"
mkdir -p "$work/types"
touch "$work/types/raw_address.h"  # The standalone test supplies a substitute.
if [[ $# -gt 0 ]]; then
    directory_in=$(dirname "$1")
    dest="$work/stack/btm"
    mkdir -p "$dest"
    cp "$1" "$dest/btm_ble_bgconn.cc"
    cp "$directory_in/btm_ble_gap.cc" "$dest/"
    (cd "$dest" && shasum -a 256 -c - <<'HASHES'
0db49abcb7ce1b0425f592c87808017780f76009779403a85bc5286907b2e42c  btm_ble_bgconn.cc
b47f320d928b08ca02ae0019a6527ab93728aa89677a90312e5aff073cfa5976  btm_ble_gap.cc
HASHES
    )
    (cd "$work" && patch -s -F 0 -p1 < "$source_patch")
    cmp "$work/joycon_wake.h" "$dest/joycon_wake.h"
    awk '/^  uint8_t filter_policy = / {keep=1}
         /^  btm_send_hci_create_connection\(/ {keep=0}
         keep' "$dest/btm_ble_bgconn.cc" > "$work/applied.inc"
    cmp "$work/selection.inc" "$work/applied.inc"
    echo 'Verified both reference files and applied the patch.'
    if [[ -f "$directory_in/../include/advertise_data_parser.h" && -f "$directory_in/../../types/raw_address.h" ]]; then
        cp "$directory_in/../include/advertise_data_parser.h" "$work/"
        cp "$directory_in/../../types/raw_address.h" "$work/types/"
        (cd "$work" && shasum -a 256 -c - <<'HASHES'
03407835188f812ce3068a885e25507a180f1ab7e881777a251e89bc84ecfd68  advertise_data_parser.h
2ad71631dbf92c8342e8a1836ab8a78803638d48ca53f6912bba3dfa50425d0f  types/raw_address.h
HASHES
        )
        awk '/^  if \(ble_evt_type_is_connectable\(evt_type\) && original_bda == bda\)/,/^  }/' \
            "$dest/btm_ble_gap.cc" > "$work/scan.inc"
    fi
fi
"${CXX:-clang++}" -std=c++17 -Wall -Wextra -Werror -I"$work" "$directory/selection-test.cpp" -o "$work/test"
"$work/test"
