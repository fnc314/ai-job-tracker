#!/usr/bin/env zsh
#MISE description="Run unified static analysis, workflow, and architectural linting (Detekt + Konsist + Arbitre)"
#MISE alias="lint"
#MISE depends=["dev:detekt", "dev:konsist", "dev:arbitre"]

print -r -- "Unified static analysis, workflow, and architectural linting completed successfully."
