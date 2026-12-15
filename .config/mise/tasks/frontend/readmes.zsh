#!/usr/bin/env zsh
#MISE description="Verify all frontend core and feature modules have valid README.md documentation"
#MISE alias="frontend:docs:readmes"

set -euo pipefail

FRONTEND_ROOT="${MISE_PROJECT_ROOT:-$(git rev-parse --show-toplevel)}/frontend"

MODULES=(
    "core/data"
    "core/design-system"
    "core/logging"
    "core/network"
    "core/navigation"
    "core/widgets"
    "features/add-job-application"
    "features/ai-apply"
    "features/documents-viewer"
    "features/companies-list"
    "features/company-details"
    "features/job-application-details"
    "features/job-applications-list"
    "features/scrape"
    "features/settings"
    "features/sign-in"
    "features/tracker-edits"
)

ERRORS=0

echo "🔍 Checking frontend module README.md documentation..."

for mod in "${MODULES[@]}"; do
    readme_path="${FRONTEND_ROOT}/${mod}/README.md"
    if [[ ! -f "${readme_path}" ]]; then
        echo "❌ Missing documentation: ${mod}/README.md"
        ERRORS=$((ERRORS + 1))
    elif [[ ! -s "${readme_path}" ]]; then
        echo "❌ Empty documentation: ${mod}/README.md"
        ERRORS=$((ERRORS + 1))
    else
        # Verify essential sections
        if ! grep -q "Quick Facts" "${readme_path}"; then
            echo "⚠️  ${mod}/README.md missing 'Quick Facts' section"
        fi
        if ! grep -q "Key Gradle" "${readme_path}"; then
            echo "⚠️  ${mod}/README.md missing 'Key Gradle' section"
        fi
        echo "✅ Found valid README: ${mod}/README.md"
    fi
done

if [[ ${ERRORS} -gt 0 ]]; then
    echo ""
    echo "❌ Validation failed: ${ERRORS} module(s) missing valid README.md files."
    exit 1
fi

echo ""
echo "🎉 All ${#MODULES[@]} frontend module READMEs are present and validated."
exit 0
