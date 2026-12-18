#!/usr/bin/env zsh
#MISE description="Run full monorepo validation across static analysis, Konsist, Arbitre, and unit test suites"
#MISE alias="check"
#MISE depends=["dev:lint", "records:test", "frontend:test"]

print -r -- "✅ Full monorepo validation passed: Detekt, Konsist, Arbitre, records tests, and frontend tests."
