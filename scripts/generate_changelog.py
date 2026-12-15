#!/usr/bin/env python3
"""Generates CHANGELOG.md organized by version/X.Y.Z sections from git history."""

from __future__ import annotations

import argparse
import re
import subprocess
from datetime import date
from pathlib import Path

RELEASE_BUMP_RE = re.compile(r"^chore\(release\):\s*bump version to\s+", re.IGNORECASE)


def parse_semver(tag_or_version: str) -> tuple[int, ...]:
    """Parses a version/X.Y.Z or X.Y.Z string into an integer tuple for sorting."""
    clean = tag_or_version.strip().removeprefix("version/").removeprefix("v")
    parts: list[int] = []
    for part in clean.split("."):
        m = re.match(r"^\d+", part)
        parts.append(int(m.group(0)) if m else 0)
    return tuple(parts)


def run_git(repo_root: Path, *args: str) -> str:
    """Executes a git command inside the repository root and returns stripped stdout."""
    proc = subprocess.run(
        ["git", *args],
        cwd=repo_root,
        capture_output=True,
        text=True,
        check=True,
    )
    return proc.stdout


def get_version_tags(repo_root: Path) -> list[str]:
    """Lists all version/* tags sorted ascending by semantic version."""
    raw = run_git(repo_root, "tag", "--no-column", "-l", "version/*")
    tags = [line.strip() for line in raw.splitlines() if line.strip()]
    tags.sort(key=parse_semver)
    return tags


def get_tag_date(repo_root: Path, ref: str) -> str:
    """Returns the YYYY-MM-DD commit/tag date for a git ref."""
    out = run_git(repo_root, "log", "-1", "--format=%cs", ref).strip()
    return out or date.today().isoformat()


def get_commit_subjects(repo_root: Path, rev_range: str) -> list[str]:
    """Fetches non-merge commit subjects for a revision range, filtering pure release bumps unless empty."""
    raw = run_git(repo_root, "log", "--no-merges", "--format=%s", rev_range)
    all_subjects = [line.strip() for line in raw.splitlines() if line.strip()]
    filtered = [subj for subj in all_subjects if not RELEASE_BUMP_RE.match(subj)]
    return filtered if filtered else all_subjects


def format_release_section(version_tag: str, release_date: str, commits: list[str], max_commits: int) -> list[str]:
    """Formats a single version/X.Y.Z release section with truncation at max_commits."""
    lines: list[str] = [f"## {version_tag} ({release_date})", ""]
    if not commits:
        lines.append("- Initial baseline release")
    elif len(commits) <= max_commits:
        for subj in commits:
            lines.append(f"- {subj}")
    else:
        for subj in commits[:max_commits]:
            lines.append(f"- {subj}")
        omitted = len(commits) - max_commits
        label = "commit" if omitted == 1 else "commits"
        lines.append(f"- *...and {omitted} additional {label} omitted*")
    lines.append("")
    return lines


def generate_changelog_markdown(
    repo_root: Path,
    max_commits: int = 20,
    next_version: str | None = None,
    next_date: str | None = None,
) -> str:
    """Builds the complete CHANGELOG.md contents ordered newest to oldest."""
    tags = get_version_tags(repo_root)
    sections: list[tuple[str, str, list[str]]] = []

    prev_tag: str | None = None
    for tag in tags:
        rev_range = tag if prev_tag is None else f"{prev_tag}..{tag}"
        tag_date = get_tag_date(repo_root, tag)
        commits = get_commit_subjects(repo_root, rev_range)
        sections.append((tag, tag_date, commits))
        prev_tag = tag

    if next_version:
        clean_next = next_version.strip().removeprefix("version/").removeprefix("v")
        next_tag = f"version/{clean_next}"
        if next_tag not in tags:
            rev_range = "HEAD" if prev_tag is None else f"{prev_tag}..HEAD"
            resolved_date = next_date or date.today().isoformat()
            commits = get_commit_subjects(repo_root, rev_range)
            sections.append((next_tag, resolved_date, commits))

    lines: list[str] = [
        "# Changelog",
        "",
        "All notable changes across tagged `version/X.Y.Z` releases are listed below from newest to oldest. "
        f"Each release lists up to {max_commits} commit messages, with omitted historical commits summarized on the 21st bullet.",
        "",
    ]

    for version_tag, release_date, commits in reversed(sections):
        lines.extend(format_release_section(version_tag, release_date, commits, max_commits))

    content = "\n".join(lines).rstrip() + "\n"
    if next_version:
        clean_next = next_version.strip().removeprefix("version/").removeprefix("v")
        expected_tag = f"version/{clean_next}"
        first_release = re.search(r"^## ([^\r\n]+)$", content, re.MULTILINE)
        if first_release is None or not first_release.group(1).startswith(f"{expected_tag} ("):
            raise ValueError(f"Generated CHANGELOG.md does not start with the requested release {expected_tag}.")
    return content


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate CHANGELOG.md from version/* git tags and commit messages.")
    parser.add_argument(
        "--output",
        default="CHANGELOG.md",
        help="Output path relative to repo root or absolute (default: CHANGELOG.md)",
    )
    parser.add_argument(
        "--max-commits",
        type=int,
        default=20,
        help="Maximum commit bullets per release before truncating with an omitted count (default: 20)",
    )
    parser.add_argument(
        "--next-version",
        default=None,
        help="Optional upcoming semantic version (X.Y.Z) to include from latest tag..HEAD",
    )
    parser.add_argument(
        "--next-date",
        default=None,
        help="Optional release date YYYY-MM-DD for --next-version (default: today)",
    )
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent
    out_path = Path(args.output)
    if not out_path.is_absolute():
        out_path = repo_root / out_path

    content = generate_changelog_markdown(
        repo_root=repo_root,
        max_commits=args.max_commits,
        next_version=args.next_version,
        next_date=args.next_date,
    )
    out_path.write_text(content, encoding="utf-8")
    print(f"✓ Generated {out_path}")


if __name__ == "__main__":
    main()
