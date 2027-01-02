#!/bin/sh
# Starts a new version. Brings back the old one when the new one does not answer.
# Use: sudo release.sh /home/deploy/rentnest.war
set -eu
new=$1
app=/opt/rentnest/rentnest.war
old=/opt/rentnest/rentnest-previous.war

healthy() {
    for _ in $(seq 30); do
        curl -fsS -o /dev/null http://127.0.0.1:8080/api/public/health 2>/dev/null && return 0
        sleep 3
    done
    return 1
}

if [ -f "$app" ]; then cp "$app" "$old"; fi
install -m 644 "$new" "$app"
systemctl reset-failed rentnest 2>/dev/null || true
systemctl restart rentnest || true
if healthy; then
    echo "The new version works"
    exit 0
fi
echo "The new version does not answer" >&2
if [ -f "$old" ]; then
    install -m 644 "$old" "$app"
    systemctl reset-failed rentnest 2>/dev/null || true
    systemctl restart rentnest
    if healthy; then echo "The old version is back" >&2; else echo "The old version does not answer either" >&2; fi
fi
exit 1
