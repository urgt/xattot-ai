#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
key="${XATTOT_KEY:-$HOME/keys/xattot-upload.jks}"
if [ -e "$key" ] || [ -e "$root/keystore.properties" ]; then
    echo "The key or keystore.properties already exists, nothing changed."; exit 1
fi
read -rsp "New password, letters and digits, at least 8: " PASS; echo
read -rsp "Repeat the password: " again; echo
[ "$PASS" = "$again" ] || { echo "Passwords differ."; exit 1; }
[[ "$PASS" =~ ^[A-Za-z0-9]{8,}$ ]] || { echo "Use only letters and digits, at least 8."; exit 1; }
export PASS
umask 077
mkdir -p "$(dirname "$key")"
keytool -genkeypair -keystore "$key" -alias upload -keyalg RSA -keysize 4096 -validity 10000 \
    -dname "CN=Xattot AI" -storepass:env PASS -keypass:env PASS
printf 'storeFile=%s\nstorePassword=%s\nkeyAlias=upload\nkeyPassword=%s\n' "$key" "$PASS" "$PASS" > "$root/keystore.properties"
echo "Done: $key. Back up this file and the password outside this computer."
