#!/usr/bin/env zsh
#MISE description="Build cross-platform design tokens via style-dictionary"
set -eu

cd "${MISE_PROJECT_ROOT}" || exit

style-dictionary build --config design-tokens/style-dictionary.config.mjs
