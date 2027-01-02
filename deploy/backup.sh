#!/bin/sh
# Saves the database and the uploaded files, and keeps 7 days. Run daily with sudo from cron.
set -eu
umask 077
folder=/var/backups/rentnest
day=$(date +%F)
mkdir -p "$folder"
mysqldump --single-transaction --no-tablespaces rentnest > "$folder/$day.sql.part"
gzip -f "$folder/$day.sql.part"
mv "$folder/$day.sql.part.gz" "$folder/$day.sql.gz"
# Photos never change, so only new ones are copied.
mkdir -p "$folder/uploads"
rsync -a /var/lib/rentnest/uploads/ "$folder/uploads/"
find "$folder" -maxdepth 1 -name '*.sql.gz' -mtime +7 -delete
