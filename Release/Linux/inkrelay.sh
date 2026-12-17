#!/bin/sh
set -eu
app_dir=$(CDPATH= cd -P "$(dirname "$0")" && pwd)
if ! command -v java >/dev/null 2>&1; then
    echo "InkRelay requires Java 17 or later with desktop support." >&2
    exit 1
fi
exec java --enable-native-access=ALL-UNNAMED -jar "$app_dir/InkRelay.jar" "$@"
