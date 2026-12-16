#!/usr/bin/env zsh
#MISE description="Run full monorepo validation across static analysis, Konsist, actionlint, and unit test suites"
#MISE alias="check"
#MISE depends=["dev:lint", "records:test", "frontend:test"]

print -r -- "✅ Full monorepo validation passed: Detekt, Konsist, actionlint, records tests, and frontend tests."
