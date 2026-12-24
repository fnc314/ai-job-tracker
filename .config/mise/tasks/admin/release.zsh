#!/usr/bin/env zsh
#MISE description="Bump version in gradle/local.versions.toml and gradle.properties, create git tag (version/X.Y.Z), and push by default"
#MISE alias="release"
#USAGE arg "[version]" help="Semantic version (e.g. 1.0.0) or bump level (patch, minor, major)"
#USAGE flag "--patch" help="Bump patch version (X.Y.(Z+1))"
#USAGE flag "--minor" help="Bump minor version (X.(Y+1).0)"
#USAGE flag "--major" help="Bump major version ((X+1).0.0)"
#USAGE flag "-n --no-push" help="Skip push, creating commit and tag locally only"
#USAGE flag "--suppress-auto-push" help="Alias to skip push, creating commit and tag locally only"
#USAGE flag "--commit-only" help="Alias to skip push, creating commit and tag locally only"

set -euo pipefail

TOML_FILE="gradle/local.versions.toml"
TOOLS_TOML_FILE="gradle/tools.versions.toml"
PROPERTIES_FILE="gradle.properties"
IOS_XCCONFIG_FILE="frontend/apps/ios/Configuration/Config.xcconfig"
AGENTS_FILE="AGENTS.md"
CHANGELOG_FILE="CHANGELOG.md"
VERSION=""
BUMP_KIND=""
NO_PUSH=false

set_bump_kind() {
    local kind="$1"
    if [[ -n "$VERSION" || ( -n "$BUMP_KIND" && "$BUMP_KIND" != "$kind" ) ]]; then
        print -r -- "❌ Error: Conflicting version/bump arguments provided." >&2
        exit 1
    fi
    BUMP_KIND="$kind"
}

for arg in "$@"; do
    case "$arg" in
        -n|--no-push|--suppress-auto-push|--commit-only)
            NO_PUSH=true
            ;;
        -p|--push)
            # Retained for backwards compatibility; push is now the default
            ;;
        --patch)
            set_bump_kind "patch"
            ;;
        --minor)
            set_bump_kind "minor"
            ;;
        --major)
            set_bump_kind "major"
            ;;
        -*)
            ;;
        *)
            case "${arg:l}" in
                patch|minor|major)
                    set_bump_kind "${arg:l}"
                    ;;
                *)
                    if [[ -n "$BUMP_KIND" || ( -n "$VERSION" && "$VERSION" != "$arg" ) ]]; then
                        print -r -- "❌ Error: Conflicting version/bump arguments provided." >&2
                        exit 1
                    fi
                    VERSION="$arg"
                    ;;
            esac
            ;;
    esac
done

TOML_VERSION_LINES=("${(@f)$(sed -n -E 's/^[[:space:]]*version[[:space:]]*=[[:space:]]*"([^"]+)"/\1/p' "$TOML_FILE")}")
CURRENT_TOML_VERSION="${TOML_VERSION_LINES[1]:-}"
LATEST_GIT_TAG_LINES=("${(@f)$(git tag --no-column -l "version/*" | sort -V)}")
LATEST_GIT_TAG="${LATEST_GIT_TAG_LINES[-1]:-}"
LATEST_GIT_TAG="${LATEST_GIT_TAG#version/}"

BASE_VERSION="${CURRENT_TOML_VERSION:-$LATEST_GIT_TAG}"
NEXT_PATCH=""
NEXT_MINOR=""
NEXT_MAJOR=""
if [[ "$BASE_VERSION" =~ ^([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
    BASE_MAJOR="${match[1]}"
    BASE_MINOR="${match[2]}"
    BASE_PATCH="${match[3]}"
    NEXT_PATCH="${BASE_MAJOR}.${BASE_MINOR}.$((BASE_PATCH + 1))"
    NEXT_MINOR="${BASE_MAJOR}.$((BASE_MINOR + 1)).0"
    NEXT_MAJOR="$((BASE_MAJOR + 1)).0.0"
fi

if [[ -n "$BUMP_KIND" ]]; then
    if [[ -z "$NEXT_PATCH" ]]; then
        print -r -- "❌ Error: Cannot compute '$BUMP_KIND' bump because base version '${BASE_VERSION:-None}' is not a valid X.Y.Z version." >&2
        exit 1
    fi
    case "$BUMP_KIND" in
        patch) VERSION="$NEXT_PATCH" ;;
        minor) VERSION="$NEXT_MINOR" ;;
        major) VERSION="$NEXT_MAJOR" ;;
    esac
elif [[ -z "$VERSION" ]]; then
    print -r -- "Current toml version: ${CURRENT_TOML_VERSION:-None}"
    print -r -- "Current highest git tag: ${LATEST_GIT_TAG:-None}"
    if [[ -n "$NEXT_PATCH" ]]; then
        print -r -- "Select release version:"
        print -r -- "  1) patch  ($NEXT_PATCH)"
        print -r -- "  2) minor  ($NEXT_MINOR)"
        print -r -- "  3) major  ($NEXT_MAJOR)"
        print -r -- "  4) custom (enter X.Y.Z)"
        read -r "CHOICE?Choice [1-4, patch/minor/major, or X.Y.Z]: "
        case "${CHOICE:l}" in
            1|patch) VERSION="$NEXT_PATCH" ;;
            2|minor) VERSION="$NEXT_MINOR" ;;
            3|major) VERSION="$NEXT_MAJOR" ;;
            4|custom) read -r "VERSION?Enter new version to release (e.g. $NEXT_PATCH): " ;;
            *) VERSION="$CHOICE" ;;
        esac
    else
        read -r "VERSION?Enter new version to release (e.g. 3.3.0): "
    fi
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

# Ensure working tree is clean, or only release version files and CHANGELOG.md are dirty
UNCOMMITTED=$(git status --porcelain | awk -v toml="$TOML_FILE" -v tools="$TOOLS_TOML_FILE" -v properties="$PROPERTIES_FILE" -v ios="$IOS_XCCONFIG_FILE" -v agents="$AGENTS_FILE" -v changelog="$CHANGELOG_FILE" 'substr($0, 4) != toml && substr($0, 4) != tools && substr($0, 4) != properties && substr($0, 4) != ios && substr($0, 4) != agents && substr($0, 4) != changelog')
if [[ -n "$UNCOMMITTED" ]]; then
    print -r -- "⚠️ Warning: Working tree has uncommitted changes outside of $TOML_FILE, $TOOLS_TOML_FILE, $PROPERTIES_FILE, $IOS_XCCONFIG_FILE, $AGENTS_FILE, and $CHANGELOG_FILE:" >&2
    git status -s >&2
    print -r -- "Please commit or stash your changes before tagging a release." >&2
    exit 1
fi

# Update gradle/local.versions.toml and gradle.properties
if [[ -f "$TOML_FILE" ]]; then
    print -r -- "📝 Updating $TOML_FILE to version = \"$VERSION\"..."
    perl -pi -e "s/^[[:space:]]*version[[:space:]]*=[[:space:]]*\"[^\"]+\"/  version = \"$VERSION\"/" "$TOML_FILE"
else
    print -r -- "❌ Error: $TOML_FILE not found." >&2
    exit 1
fi

if [[ -f "$TOOLS_TOML_FILE" ]]; then
    print -r -- "📝 Updating $TOOLS_TOML_FILE to version = \"$VERSION\"..."
    perl -pi -e "s/^[[:space:]]*version[[:space:]]*=[[:space:]]*\"[^\"]+\"/  version = \"$VERSION\"/" "$TOOLS_TOML_FILE"
fi

if [[ -f "$PROPERTIES_FILE" ]]; then
    print -r -- "📝 Updating $PROPERTIES_FILE to version=$VERSION..."
    perl -pi -e "s/^[[:space:]]*version[[:space:]]*=[[:space:]]*.*/version=$VERSION/" "$PROPERTIES_FILE"
fi

if [[ -f "$IOS_XCCONFIG_FILE" ]]; then
    print -r -- "📝 Updating $IOS_XCCONFIG_FILE to MARKETING_VERSION=$VERSION..."
    perl -pi -e "s/^MARKETING_VERSION=.*/MARKETING_VERSION=$VERSION/" "$IOS_XCCONFIG_FILE"
fi

if [[ -f "$AGENTS_FILE" ]]; then
    print -r -- "📝 Updating $AGENTS_FILE to framework_version: $VERSION..."
    perl -pi -e "s/^framework_version:[[:space:]]*.*/framework_version: $VERSION/" "$AGENTS_FILE"
fi

if [[ ! -f "scripts/generate_changelog.py" ]]; then
    print -r -- "❌ Error: scripts/generate_changelog.py not found; refusing to create a release without an updated changelog." >&2
    exit 1
fi

print -r -- "📝 Generating $CHANGELOG_FILE for version/$VERSION..."
python3 scripts/generate_changelog.py --next-version "$VERSION" --output "$CHANGELOG_FILE"

STAGE_FILES=("$TOML_FILE" "$PROPERTIES_FILE" "$CHANGELOG_FILE")
if [[ -f "$TOOLS_TOML_FILE" ]]; then
    STAGE_FILES+=("$TOOLS_TOML_FILE")
fi
if [[ -f "$IOS_XCCONFIG_FILE" ]]; then
    STAGE_FILES+=("$IOS_XCCONFIG_FILE")
fi
if [[ -f "$AGENTS_FILE" ]]; then
    STAGE_FILES+=("$AGENTS_FILE")
fi
git add "${STAGE_FILES[@]}"
git commit -m "chore(release): bump version to $VERSION"
print -r -- "✓ Committed ${STAGE_FILES[*]} bump."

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


