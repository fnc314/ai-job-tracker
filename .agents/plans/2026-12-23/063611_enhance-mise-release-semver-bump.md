# Implementation Plan: Enhance `mise run release` with Semver Bump Keywords & Interactive Selector

**Status:** Completed  
**Date:** 2026-12-23  
**Target:** repository-wide  
**Harness:** Antigravity  
**Model:** Gemini  
**Session:** 11dbcf41-3359-48f6-b298-6342024423a5  

---

## 1. Executive Summary & Goals

Enhance [`.config/mise/tasks/admin/release.zsh`](file:///Users/fnc314/Code/ai/ai-job-tracker/.config/mise/tasks/admin/release.zsh) (`mise run release` / `mise run admin:release`) so callers no longer need to know the next version number beforehand:

1. **Positional semver bump keywords (preferred):**
   - `mise run release patch` → `X.Y.(Z+1)`
   - `mise run release minor` → `X.(Y+1).0`
   - `mise run release major` → `(X+1).0.0`
   - Explicit versions (`mise run release 5.18.0`, `v5.18.0`, `version/5.18.0`) remain fully supported.
2. **Flag equivalents:**
   - `mise run release --patch`
   - `mise run release --minor`
   - `mise run release --major`
3. **Interactive selector when invoked with no version/bump argument (`mise run release`):**
   - Displays current `gradle/local.versions.toml` version and highest `version/*` git tag.
   - Presents `patch`, `minor`, and `major` with their computed resulting versions (e.g., `patch (5.17.3)`, `minor (5.18.0)`, `major (6.0.0)`), plus a `custom` option (or direct `X.Y.Z` entry).
4. **Regenerated task docs & completions:**
   - Keep `#USAGE` metadata accurate so `mise run docs:tasks` (`docs/mise/admin-release.zsh.md`) and `mise run completions:generate` reflect the new arguments and flags.

---

## 2. Architecture & Design Principles

- **Base version authority:** Compute `NEXT_PATCH`, `NEXT_MINOR`, and `NEXT_MAJOR` from `CURRENT_TOML_VERSION` (read from `gradle/local.versions.toml`), falling back to `LATEST_GIT_TAG` if `CURRENT_TOML_VERSION` is absent.
- **Strict conflict detection:** If a user passes conflicting bump specifiers (e.g., `--patch --minor`, or `minor --major`, or `5.18.0 --patch`), fail fast with a clear error message and exit code `1`.
- **Backwards compatibility:** Preserve all existing flags (`-n`/`--no-push`, `--suppress-auto-push`, `--commit-only`, `-p`/`--push`), explicit version formats (`X.Y.Z`, `vX.Y.Z`, `version/X.Y.Z`), working-tree cleanliness checks, changelog generation, tagging, and push behavior.
- **No external dependencies:** Pure `zsh` arithmetic and `read` so the script works in any terminal without requiring `gum`/`fzf`.

---

## 3. Proposed Changes & Implementation Steps

### Step 1: Persist Canonical Plan & Register in `.agents/plans/README.md`

- Copy this plan to `.agents/plans/2026-12-23/063611_enhance-mise-release-semver-bump.md` and register it in `.agents/plans/README.md` (with status updated to `In Progress`, then `Completed` upon verification).

---

### Step 2: Update `.config/mise/tasks/admin/release.zsh`

#### [MODIFY] [release.zsh](file:///Users/fnc314/Code/ai/ai-job-tracker/.config/mise/tasks/admin/release.zsh)

1. **Update `#USAGE` metadata:**

   ```zsh
   #USAGE arg "[version]" help="Semantic version (e.g. 1.0.0) or bump level (patch, minor, major)"
   #USAGE flag "--patch" help="Bump patch version (X.Y.(Z+1))"
   #USAGE flag "--minor" help="Bump minor version (X.(Y+1).0)"
   #USAGE flag "--major" help="Bump major version ((X+1).0.0)"
   #USAGE flag "-n --no-push" help="Skip push, creating commit and tag locally only"
   #USAGE flag "--suppress-auto-push" help="Alias to skip push, creating commit and tag locally only"
   #USAGE flag "--commit-only" help="Alias to skip push, creating commit and tag locally only"
   ```

2. **Parse `--patch`, `--minor`, `--major`, and positional `patch|minor|major|<X.Y.Z>` with conflict detection:**
   - Track `BUMP_KIND=""` and `VERSION=""`.
   - On `--patch` / `--minor` / `--major`: if `BUMP_KIND` or `VERSION` is already set, print an error and exit `1`; otherwise set `BUMP_KIND`.
   - On positional arg: lowercase-check for `patch` / `minor` / `major`; if matched, set `BUMP_KIND` (erroring if `BUMP_KIND` or `VERSION` is already set). Otherwise set `VERSION="$arg"` (erroring if `BUMP_KIND` is already set).

3. **Compute next semver candidates from `BASE_VERSION`:**

   ```zsh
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
   ```

4. **Resolve `BUMP_KIND` to `VERSION`:**
   - If `BUMP_KIND` is non-empty and `NEXT_PATCH` is empty (base version is missing or non-semver), print an error and exit `1`.
   - Map `patch` → `$NEXT_PATCH`, `minor` → `$NEXT_MINOR`, `major` → `$NEXT_MAJOR`.

5. **Interactive prompt when both `VERSION` and `BUMP_KIND` are empty:**
   - Print `Current toml version` and `Current highest git tag`.
   - If `NEXT_PATCH` is available, display:

     ```text
     Select release version:
       1) patch  (5.17.3)
       2) minor  (5.18.0)
       3) major  (6.0.0)
       4) custom (enter X.Y.Z)
     ```

     and prompt: `Choice [1-4, patch/minor/major, or X.Y.Z]:`
     - `1` or `patch` → `VERSION="$NEXT_PATCH"`
     - `2` or `minor` → `VERSION="$NEXT_MINOR"`
     - `3` or `major` → `VERSION="$NEXT_MAJOR"`
     - `4` or `custom` → `read -r "VERSION?Enter new version to release (e.g. $NEXT_PATCH): "`
     - Any other input → treated as `VERSION` and validated by the existing semver regex.
   - If `NEXT_PATCH` is unavailable, fall back to the existing `read -r "VERSION?Enter new version to release (e.g. 3.3.0): "`.

6. **Align iOS & Android app versions:**
   - **Android (`frontend/apps/android/build.gradle.kts`)**: Already uses `versionName = local.versions.version.get()`, so it automatically stays aligned with `gradle/local.versions.toml` (no change needed).
   - **iOS (`frontend/apps/ios/Configuration/Config.xcconfig`)**: Currently has `MARKETING_VERSION=5.13.1` (drifted from `5.17.2`). Update `release.zsh` to:
     - Define `IOS_XCCONFIG_FILE="frontend/apps/ios/Configuration/Config.xcconfig"`.
     - Include `$IOS_XCCONFIG_FILE` in the allowed dirty-file check.
     - Update `MARKETING_VERSION=$VERSION` in `$IOS_XCCONFIG_FILE` via `perl -pi -e "s/^MARKETING_VERSION=.*/MARKETING_VERSION=$VERSION/" "$IOS_XCCONFIG_FILE"`.
     - Stage `$IOS_XCCONFIG_FILE` in `git add` alongside `gradle/local.versions.toml`, `gradle.properties`, and `CHANGELOG.md`.

---

### Step 3: Regenerate Task Docs & Completions

- Run `mise run docs:tasks` to update `docs/mise/admin-release.zsh.md`.
- Run `mise run completions:generate` to update Zsh completions.

---

## 4. Verification Plan & Testing Checklist

### Automated Checks

- `zsh -n .config/mise/tasks/admin/release.zsh` — syntax validation.
- Test conflict & error handling (exits non-zero before touching git):
  - `mise run release --patch --minor` → fails with conflict error.
  - `mise run release patch --major` → fails with conflict error.
  - `mise run release 5.18.0 --patch` → fails with conflict error.
  - `mise run release not-a-version` → fails with semver error.
- Test version resolution & interactive prompt in an isolated temporary git worktree (or mocked `TOML_FILE` / stdin pipe with `--no-push`, then clean up the temporary worktree without pushing):
  - `patch` / `--patch` resolves `5.17.2` → `5.17.3`.
  - `minor` / `--minor` resolves `5.17.2` → `5.18.0`.
  - `major` / `--major` resolves `5.17.2` → `6.0.0`.
  - Interactive prompt displays `patch (5.17.3)`, `minor (5.18.0)`, `major (6.0.0)` and accepts `1`/`2`/`3`/`4`/`patch`/`minor`/`major`/`X.Y.Z`.
- `mise run docs:tasks` — verify `docs/mise/admin-release.zsh.md` renders cleanly.

---

## 5. Bookkeeping

- [x] Plan persisted at `.agents/plans/2026-12-23/063611_enhance-mise-release-semver-bump.md`
- [x] Registry `.agents/plans/README.md` row added / status synchronized
- [x] `docs/mise/admin-release.zsh.md` regenerated via `mise run docs:tasks`
- [x] Verification checks passed
- [ ] Commit all changes and push to `origin/main`
- [ ] Run `mise run release minor` to demonstrate the new semver bump keyword and publish `5.18.0`
