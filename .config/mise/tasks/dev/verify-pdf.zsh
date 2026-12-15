#!/usr/bin/env zsh
#MISE description="Verify that a generated PDF has the expected pages and extractable text"
#MISE alias="verify-pdf"
#USAGE arg "<pdf>" help="Path to PDF file"
#USAGE flag "-p --pages <count>" help="Expected number of pages"
#USAGE flag "-m --min-chars <count>" help="Minimum characters expected"
#USAGE flag "-c --contains <text>" help="Substring that must be present in extractable text"

set -euo pipefail

PDF=""
EXPECTED_PAGES=""
MIN_CHARS=1
CONTAINS=()

while (( $# > 0 )); do
    case "$1" in
        -p|--pages)
            EXPECTED_PAGES="$2"
            shift 2
            ;;
        -m|--min-chars)
            MIN_CHARS="$2"
            shift 2
            ;;
        -c|--contains)
            CONTAINS+=("$2")
            shift 2
            ;;
        *)
            if [[ -z "$PDF" ]]; then
                PDF="$1"
                shift
            else
                print -r -- "Unexpected argument: $1" >&2
                exit 1
            fi
            ;;
    esac
done

if [[ -z "$PDF" ]]; then
    print -r -- "Usage: verify-pdf <pdf> [--pages N] [--min-chars N] [--contains TEXT]" >&2
    exit 1
fi

if [[ ! -f "$PDF" ]]; then
    print -r -- "error: PDF does not exist: $PDF" >&2
    exit 1
fi

if ! command -v pdftotext >/dev/null 2>&1 || ! command -v pdfinfo >/dev/null 2>&1; then
    print -r -- "error: required command 'pdfinfo' or 'pdftotext' was not found; install poppler" >&2
    exit 1
fi

if [[ -n "$EXPECTED_PAGES" ]]; then
    ACTUAL_PAGES=$(pdfinfo "$PDF" | awk '/^Pages:/ {print $2}')
    if [[ "$ACTUAL_PAGES" != "$EXPECTED_PAGES" ]]; then
        print -r -- "error: expected $EXPECTED_PAGES page(s), but found $ACTUAL_PAGES" >&2
        exit 1
    fi
fi

EXTRACTED_TEXT=$(pdftotext "$PDF" -)
CHAR_COUNT=$(print -rn "$EXTRACTED_TEXT" | tr -d '[:space:]' | wc -c | tr -d ' ')

if (( "$CHAR_COUNT" < "$MIN_CHARS" )); then
    print -r -- "error: expected at least $MIN_CHARS character(s) of extractable text, but found $CHAR_COUNT" >&2
    exit 1
fi

for NEEDLE in "${CONTAINS[@]}"; do
    if ! print -r -- "$EXTRACTED_TEXT" | grep -Fq -- "$NEEDLE"; then
        print -r -- "error: missing required text: '$NEEDLE'" >&2
        exit 1
    fi
done

print -r -- "✓ PDF verification passed: $PDF"
