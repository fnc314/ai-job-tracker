## `admin:release`

Bump version in gradle/local.versions.toml and gradle.properties, create git tag (version/X.Y.Z), and push by default

- **Usage:** `admin:release [FLAGS] [version]`
- **Aliases:** `release`

### Arguments

- **`[version]`** — Semantic version (e.g. 1.0.0) or bump level (patch, minor, major)

### Flags

- **`--patch`** — Bump patch version (X.Y.(Z+1))
- **`--minor`** — Bump minor version (X.(Y+1).0)
- **`--major`** — Bump major version ((X+1).0.0)
- **`-n --no-push`** — Skip push, creating commit and tag locally only
- **`--suppress-auto-push`** — Alias to skip push, creating commit and tag locally only
- **`--commit-only`** — Alias to skip push, creating commit and tag locally only
