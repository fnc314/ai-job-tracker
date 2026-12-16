#!/usr/bin/env zsh
#MISE description="Bump version in gradle/local.versions.toml, gradle.properties, and pyproject.toml, create git tag (version/X.Y.Z), and push by default"
#MISE alias="release"
#USAGE arg "[version]" help="Semantic version to release (e.g. 1.0.0)"
#USAGE flag "-n --no-push" help="Skip push, creating commit and tag locally only"
#USAGE flag "--suppress-auto-push" help="Alias to skip push, creating commit and tag locally only"
#USAGE flag "--commit-only" help="Alias to skip push, creating commit and tag locally only"

set -euo pipefail

TOML_FILE="gradle/local.versions.toml"
PROPERTIES_FILE="gradle.properties"
PYPROJECT_FILE="pyproject.toml"
UV_LOCK_FILE="uv.lock"
CHANGELOG_FILE="CHANGELOG.md"
VERSION=""
NO_PUSH=false

for arg in "$@"; do
    case "$arg" in
        -n|--no-push|--suppress-auto-push|--commit-only)
            NO_PUSH=true
            ;;
        -p|--push)
            # Retained for backwards compatibility; push is now the default
            ;;
        -*)
            ;;
        *)
            if [[ -z "$VERSION" ]]; then
                VERSION="$arg"
            fi
            ;;
    esac
done

TOML_VERSION_LINES=("${(@f)$(sed -n -E 's/^[[:space:]]*version[[:space:]]*=[[:space:]]*"([^"]+)"/\1/p' "$TOML_FILE")}")
CURRENT_TOML_VERSION="${TOML_VERSION_LINES[1]:-}"
LATEST_GIT_TAG_LINES=("${(@f)$(git tag --no-column -l "version/*" | sort -V)}")
LATEST_GIT_TAG="${LATEST_GIT_TAG_LINES[-1]:-}"
LATEST_GIT_TAG="${LATEST_GIT_TAG#version/}"

if [[ -z "$VERSION" ]]; then
    print -r -- "Current toml version: ${CURRENT_TOML_VERSION:-None}"
    print -r -- "Current highest git tag: ${LATEST_GIT_TAG:-None}"
    read -r "VERSION?Enter new version to release (e.g. 3.3.0): "
fi

VERSION="${VERSION#version/}"
VERSION="${VERSION#v}"

if [[ ! "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    print -r -- "❌ Error: Version '$VERSION' does not follow semantic versioning (X.Y.Z, e.g. 1.0.0)." >&2
    exit 1
fi

TAG_NAME="version/$VERSION"

if [[ "$(git tag --list "$TAG_NAME")" == "$TAG_NAME" ]]; then
    print -r -- "❌ Error: Git tag '$TAG_NAME' already exists." >&2
    exit 1
fi

# Ensure working tree is clean, or only version/changelog files are dirty
UNCOMMITTED=$(git status --porcelain | awk -v toml="$TOML_FILE" -v properties="$PROPERTIES_FILE" -v pyproject="$PYPROJECT_FILE" -v uvlock="$UV_LOCK_FILE" -v changelog="$CHANGELOG_FILE" 'substr($0, 4) != toml && substr($0, 4) != properties && substr($0, 4) != pyproject && substr($0, 4) != uvlock && substr($0, 4) != changelog')
if [[ -n "$UNCOMMITTED" ]]; then
    print -r -- "⚠️ Warning: Working tree has uncommitted changes outside of $TOML_FILE, $PROPERTIES_FILE, $PYPROJECT_FILE, $UV_LOCK_FILE, and $CHANGELOG_FILE:" >&2
    git status -s >&2
    print -r -- "Please commit or stash your changes before tagging a release." >&2
    exit 1
fi

# Update gradle/local.versions.toml, gradle.properties, and pyproject.toml
if [[ -f "$TOML_FILE" ]]; then
    print -r -- "📝 Updating $TOML_FILE to version = \"$VERSION\"..."
    perl -pi -e "s/^[[:space:]]*version[[:space:]]*=[[:space:]]*\"[^\"]+\"/  version = \"$VERSION\"/" "$TOML_FILE"
else
    print -r -- "❌ Error: $TOML_FILE not found." >&2
    exit 1
fi

if [[ -f "$PROPERTIES_FILE" ]]; then
    print -r -- "📝 Updating $PROPERTIES_FILE to version=$VERSION..."
    perl -pi -e "s/^[[:space:]]*version[[:space:]]*=[[:space:]]*.*/version=$VERSION/" "$PROPERTIES_FILE"
fi

if [[ -f "$PYPROJECT_FILE" ]]; then
    print -r -- "📝 Updating $PYPROJECT_FILE to version = \"$VERSION\"..."
    VERSION="$VERSION" perl -0777 -pi -e 's/(\[project\][^\[]*?\n[ \t]*version[ \t]*=[ \t]*")[^"]+(")/$1.$ENV{VERSION}.$2/se' "$PYPROJECT_FILE"
    if [[ -f "$UV_LOCK_FILE" ]] && command -v uv >/dev/null 2>&1; then
        print -r -- "📝 Refreshing $UV_LOCK_FILE for version $VERSION..."
        uv lock --quiet
    fi
fi

if [[ ! -f "scripts/generate_changelog.py" ]]; then
    print -r -- "❌ Error: scripts/generate_changelog.py not found; refusing to create a release without an updated changelog." >&2
    exit 1
fi

print -r -- "📝 Generating $CHANGELOG_FILE for version/$VERSION..."
python3 scripts/generate_changelog.py --next-version "$VERSION" --output "$CHANGELOG_FILE"

FILES_TO_STAGE=("$TOML_FILE" "$PROPERTIES_FILE" "$CHANGELOG_FILE")
if [[ -f "$PYPROJECT_FILE" ]]; then
    FILES_TO_STAGE+=("$PYPROJECT_FILE")
fi
if [[ -f "$UV_LOCK_FILE" ]]; then
    FILES_TO_STAGE+=("$UV_LOCK_FILE")
fi
git add "${FILES_TO_STAGE[@]}"
git commit -m "chore(release): bump version to $VERSION"
print -r -- "✓ Committed ${FILES_TO_STAGE[*]} bump."

BRANCH=$(git branch --show-current)
if [[ -z "$BRANCH" ]]; then
    print -ru2 -- "❌ Error: Cannot create a release tag from a detached HEAD."
    exit 1
fi
print -r -- "🚀 Creating git tag '$TAG_NAME' on branch '$BRANCH'..."
git tag -a "$TAG_NAME" -m "Release version $VERSION"
print -r -- "✓ Created annotated tag: $TAG_NAME"

if [[ "$NO_PUSH" == true ]]; then
    print -r -- ""
    print -r -- "Tag created locally (--no-push/--commit-only specified). When ready to publish:"
    print -r -- "   git push origin $BRANCH"
    print -r -- "   git push origin $TAG_NAME"
else
    print -r -- "Pushing '$BRANCH' and '$TAG_NAME' to origin..."
    git push origin "$BRANCH"
    git push origin "$TAG_NAME"
    print -r -- "✓ Pushed commit and tag to remote origin."
fi


