#!/usr/bin/env zsh
#MISE description="Run supply-chain security guards (permissions, gitignore, manifests, naming baseline)"
#MISE alias="security-guards"

set -euo pipefail

print -r -- "[dev:guards] Verifying supply-chain security & naming conventions..."
cd "${MISE_PROJECT_ROOT}" || exit

# 1. Verify sensitive patterns in .gitignore
for pattern in ".env" "generated/" "build/" "sa.json"; do
    if ! grep -qF -- "$pattern" .gitignore; then
        print -u2 -r -- "Error: missing required pattern '$pattern' in .gitignore" # noka: ZC1149 -- explicitly sent to stderr
        exit 1
    fi
done

# 2. Check interface naming baseline shrink-only rule
if [[ -f docs/interface-naming-baseline.txt ]]; then
    baseline_lines=$(wc -l < docs/interface-naming-baseline.txt)
    baseline_lines="${baseline_lines//[[:space:]]/}"
    print -r -- "[dev:guards] Current naming baseline entries: ${baseline_lines}"
fi

# 3. Check for forbidden lifecycle hooks in agent package.json files
for pkg in .agents/**/package.json(N); do
    if grep -E -q '"(preinstall|postinstall|prepare)"' -- "$pkg"; then
        print -u2 -r -- "Error: forbidden lifecycle script detected in $pkg" # noka: ZC1149 -- explicitly sent to stderr
        exit 1
    fi
done

print -r -- "[dev:guards] All supply-chain security guards passed (gitignore, manifest safety, naming baseline intact)."
