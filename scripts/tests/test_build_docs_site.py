from __future__ import annotations

import tempfile
import unittest
from pathlib import Path

from scripts.build_docs_site import (
    GITHUB_REPOSITORY_URL,
    build_site,
    convert_markdown_to_simple_html,
    disable_missing_dokka_links,
    find_broken_local_links,
    get_current_git_version,
    validate_changelog_release,
)
from scripts.generate_changelog import generate_changelog_markdown


class BuildDocsSiteTest(unittest.TestCase):
    def test_markdown_links_resolve_to_repository_sources_and_local_assets(self) -> None:
        rendered = convert_markdown_to_simple_html(
            "[License](LICENSE) ![Logo](assets/logo.svg)",
            GITHUB_REPOSITORY_URL,
        )

        self.assertIn('href="https://github.com/fnc314/ai-job-tracker/blob/main/LICENSE"', rendered)
        self.assertIn('src="../assets/logo.svg"', rendered)

    def test_changelog_generator_puts_requested_release_first(self) -> None:
        repo_root = Path(__file__).resolve().parents[2]
        version = get_current_git_version(repo_root).removeprefix("version/")
        major, minor, patch = (int(part) for part in version.split("."))
        next_version = f"{major}.{minor}.{patch + 1}"
        changelog = generate_changelog_markdown(repo_root, next_version=next_version, next_date="2026-01-01")

        first_release = next(line for line in changelog.splitlines() if line.startswith("## "))
        self.assertEqual(f"## version/{next_version} (2026-01-01)", first_release)

    def test_generated_site_contains_latest_release_and_all_local_links_resolve(self) -> None:
        with tempfile.TemporaryDirectory() as temporary_directory:
            site_root = Path(temporary_directory) / "site"
            build_site(site_root, "ai-job-tracker.fnc314.dev", Path(temporary_directory) / "navgraph")

            changelog = (site_root / "changelog" / "index.html").read_text(encoding="utf-8")
            self.assertIn(get_current_git_version(Path(__file__).resolve().parents[2]), changelog)
            self.assertEqual([], find_broken_local_links(site_root))

    def test_missing_dokka_page_links_are_disabled_instead_of_published_as_404s(self) -> None:
        with tempfile.TemporaryDirectory() as temporary_directory:
            site_root = Path(temporary_directory)
            dokka_root = site_root / "dokka"
            dokka_root.mkdir()
            (dokka_root / "index.html").write_text(
                '<a href="missing/index.html">missing</a><a href="available.html">available</a>',
                encoding="utf-8",
            )
            (dokka_root / "available.html").write_text("available", encoding="utf-8")

            self.assertEqual(1, disable_missing_dokka_links(site_root))
            rendered = (dokka_root / "index.html").read_text(encoding="utf-8")
            self.assertNotIn('href="missing/index.html"', rendered)
            self.assertIn('aria-disabled="true"', rendered)
            self.assertEqual([], find_broken_local_links(site_root))

    def test_link_validator_reports_missing_local_files_and_anchors(self) -> None:
        with tempfile.TemporaryDirectory() as temporary_directory:
            site_root = Path(temporary_directory)
            (site_root / "index.html").write_text(
                '<a href="missing.png">missing file</a><a href="#missing">missing anchor</a>',
                encoding="utf-8",
            )

            self.assertEqual(
                ["index.html -> missing.png", "index.html -> #missing (missing anchor)"],
                find_broken_local_links(site_root),
            )

    def test_changelog_requires_the_latest_release_first(self) -> None:
        with self.assertRaisesRegex(ValueError, "must start with the latest release"):
            validate_changelog_release(
                "# Changelog\n\n## version/1.0.0 (2026-01-01)\n\n- old release\n",
                "version/1.1.0",
            )


if __name__ == "__main__":
    unittest.main()