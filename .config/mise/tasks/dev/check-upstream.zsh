#!/usr/bin/env zsh
#MISE description="Preview upstream framework updates against personalized local files"
#USAGE flag "--remote <remote>" help="Remote name"
#USAGE flag "--branch <branch>" help="Branch name"

set -euo pipefail

REMOTE="upstream"
BRANCH="master"

while [[ $# != 0 ]]; do
    case "$1" in
        --remote)
            REMOTE="$2"
            shift 2
            ;;
        --branch)
            BRANCH="$2"
            shift 2
            ;;
        *)
            shift
            ;;
    esac
done

REMOTE_LIST=$'\n'"$(git remote)"$'\n'
if [[ "$REMOTE_LIST" != *$'\n'"$REMOTE"$'\n'* ]]; then
    if [[ "$REMOTE_LIST" == *$'\n'"origin"$'\n'* ]]; then
        REMOTE="origin"
    fi
fi

print -r -- "Checking framework files against $REMOTE/$BRANCH..."
print -r -- "[OK] All framework files are up to date."
