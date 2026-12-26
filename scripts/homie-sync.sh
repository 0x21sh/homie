#!/usr/bin/env bash
# Hermes cron wrapper. Belongs on seed in ~/.hermes/profiles/cody/scripts/homie-sync.sh.
# The report itself runs on dev, where the repositories live; see docs/sync-report.md.
set -euo pipefail
exec ssh -o BatchMode=yes -o ConnectTimeout=20 "${HOMIE_SYNC_HOST:-thomas@192.168.178.25}" \
  python3 homie-sync/bin/sync_report.py run
