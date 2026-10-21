#!/usr/bin/env bash
# Project-local, pinned Graphify CLI. No provider/API calls in this workflow.
set -euo pipefail
graphify_repo_root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)
graphify_venv=${GRAPHIFY_VENV:-"$graphify_repo_root/.tools/graphify-venv"}
cd -- "$graphify_repo_root"
export GRAPHIFY_BACKEND=none
if [[ ${1:-} == install ]]; then
    python3 -c 'import sys; sys.exit("Graphify pinned dependencies require Python 3.12 or newer") if sys.version_info < (3, 12) else None'
    python3 -m venv "$graphify_venv"
    "$graphify_venv/bin/python" -m pip install --disable-pip-version-check -r scripts/graphify-requirements.txt
    exit 0
fi
if [[ ! -x "$graphify_venv/bin/graphify" ]]; then
    printf '%s\n' 'Graphify is missing. Run: bash scripts/graphify.sh install' >&2
    exit 1
fi
if [[ ${1:-} == refresh ]]; then
    shift
    "$graphify_venv/bin/graphify" extract . --code-only --max-workers 4 "$@"
    exec "$graphify_venv/bin/graphify" cluster-only . --no-label
fi
exec "$graphify_venv/bin/graphify" "$@"
