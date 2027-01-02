#!/bin/sh
# Makes the list of Cloudflare addresses that Nginx trusts. Run it with sudo before the first start of Nginx.
set -eu
new=$(mktemp)
trap 'rm -f "$new"' EXIT
for list in ips-v4 ips-v6; do
    curl -fsS "https://www.cloudflare.com/$list" | tr -d '\r' | sed '/^$/d; s/^/set_real_ip_from /; s/$/;/' >> "$new"
    echo >> "$new"
done
# An error page must never become the list.
grep -Eq '^set_real_ip_from [0-9.]+/[0-9]+;$' "$new"
if grep -Evq '^(set_real_ip_from [0-9a-fA-F.:]+/[0-9]+;)?$' "$new"; then
    echo "The list from Cloudflare looks wrong" >&2
    exit 1
fi
install -m 644 "$new" /etc/nginx/cloudflare-ips.conf
