#!/usr/bin/env zsh
# Safeguard wrapper around `skills` CLI that intercepts global (-g / --global)
# installs and requires explicit interactive confirmation before proceeding.
set -euo pipefail

has_global=false
for arg in "$@"; do
  if [[ "$arg" == "-g" || "$arg" == "--global" ]]; then
    has_global=true
    break
  fi
done

if [[ "$has_global" == true ]]; then
  print -u2 -- "WARNING: Global skill installation (-g / --global) pollutes all workspaces and inflates /context."
  print -u2 -- "Prefer project-scoped installation via: mise run skills:install --<tool>"
  if [[ ! -t 0 ]]; then
    print -u2 -- "Aborted: non-interactive shell cannot confirm global install."
    exit 1
  fi
  read -r -q "REPLY?Proceed with global install anyway? [y/N] "
  print -u2 -- ""
  if [[ "$REPLY" != "y" && "$REPLY" != "Y" ]]; then
    print -u2 -- "Aborted global skill installation."
    exit 1
  fi
fi

exec mise exec -- skills "$@"
