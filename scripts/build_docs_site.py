#!/usr/bin/env python3
"""Builds and assembles the public documentation site for GitHub Pages.

Aggregates:
- Landing page with Material 3 design tokens.
- Root README.md converted to styled HTML.
- Generated Dokka HTML documentation from root dokka/.
- Generated Mise task docs from docs/mise/.
- CNAME and .nojekyll for GitHub Pages custom domain routing.
"""

from __future__ import annotations

import argparse
import html
import os
import re
import shutil
import subprocess
import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit, urlunsplit

GITHUB_REPOSITORY_URL = "https://github.com/fnc314/ai-job-tracker"


def get_current_git_version(repo_root: Path) -> str:
    """Detect current highest semantic version from git tags or fallback."""
    try:
        proc = subprocess.run(
            ["git", "tag", "--no-column", "-l", "version/*"],
            cwd=repo_root,
            capture_output=True,
            text=True,
            check=True,
        )
        tags = [line.strip().removeprefix("version/") for line in proc.stdout.splitlines() if line.strip()]
        if not tags:
            return "version/2.0.0"
        # Sort semantic versions
        def parse_semver(v: str) -> tuple[int, ...]:
            parts = v.split(".")
            nums = []
            for p in parts:
                digits = re.match(r"^\d+", p)
                nums.append(int(digits.group(0)) if digits else 0)
            return tuple(nums)
        tags.sort(key=parse_semver)
        return f"version/{tags[-1]}"
    except Exception:
        return "version/2.0.0"


def markdown_heading_slug(heading: str) -> str:
    """Creates a stable fragment identifier for a rendered Markdown heading."""
    plain_text = re.sub(r"<[^>]*>", "", heading)
    plain_text = re.sub(r"[`*_~]", "", plain_text)
    plain_text = html.unescape(plain_text)
    plain_text = re.sub(r"^\s*\d+[.)]\s*", "", plain_text)
    return re.sub(r"[^a-z0-9]+", "-", plain_text.lower()).strip("-")


def resolve_markdown_link(target: str, repo_base_url: str | None) -> str:
    """Keeps site assets local and routes other relative links to their repository source."""
    parsed_target = urlsplit(target.strip())
    if not repo_base_url or parsed_target.scheme or parsed_target.netloc or not parsed_target.path:
        return target

    relative_path = parsed_target.path.removeprefix("./").lstrip("/")
    if relative_path.startswith("assets/"):
        resolved_path = f"../{relative_path}"
        return urlunsplit(("", "", resolved_path, parsed_target.query, parsed_target.fragment))

    repository = urlsplit(repo_base_url)
    return urlunsplit(
        (
            repository.scheme,
            repository.netloc,
            f"{repository.path.rstrip('/')}/blob/main/{relative_path}",
            parsed_target.query,
            parsed_target.fragment,
        )
    )


class _LocalLinkParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.links: list[str] = []
        self.anchors: set[str] = set()

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        attributes = dict(attrs)
        for attribute in ("href", "src"):
            value = attributes.get(attribute)
            if value:
                self.links.append(value)
        for attribute in ("id", "name"):
            value = attributes.get(attribute)
            if value:
                self.anchors.add(value)


def _is_missing_site_target(site_root: Path, html_file: Path, target_url: str) -> bool:
    parsed_url = urlsplit(target_url)
    if parsed_url.scheme or parsed_url.netloc:
        return False

    relative_path = unquote(parsed_url.path)
    target = (site_root / relative_path.lstrip("/")) if relative_path.startswith("/") else (
        html_file.parent / relative_path
    )
    if not relative_path:
        target = html_file
    target = target.resolve()
    try:
        target.relative_to(site_root)
    except ValueError:
        return True
    if target.is_dir():
        target = (target / "index.html").resolve()
    return not target.exists()


class _UnavailableLinkDisabler(HTMLParser):
    def __init__(self, site_root: Path, html_file: Path) -> None:
        super().__init__(convert_charrefs=False)
        self.site_root = site_root
        self.html_file = html_file
        self.parts: list[str] = []
        self.disabled_count = 0

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        attributes = dict(attrs)
        href = attributes.get("href")
        start_tag = self.get_starttag_text()
        if tag.lower() == "a" and href and _is_missing_site_target(self.site_root, self.html_file, href):
            start_tag = re.sub(r"\s+href\s*=\s*(?:\"[^\"]*\"|'[^']*'|[^\s>]+)", "", start_tag, count=1, flags=re.IGNORECASE)
            start_tag = start_tag[:-1] + ' aria-disabled="true">'
            self.disabled_count += 1
        self.parts.append(start_tag)

    def handle_endtag(self, tag: str) -> None:
        self.parts.append(f"</{tag}>")

    def handle_data(self, data: str) -> None:
        self.parts.append(data)

    def handle_entityref(self, name: str) -> None:
        self.parts.append(f"&{name};")

    def handle_charref(self, name: str) -> None:
        self.parts.append(f"&#{name};")

    def handle_comment(self, data: str) -> None:
        self.parts.append(f"<!--{data}-->")

    def handle_decl(self, decl: str) -> None:
        self.parts.append(f"<!{decl}>")

    def handle_pi(self, data: str) -> None:
        self.parts.append(f"<?{data}>")


def disable_missing_dokka_links(site_root: Path) -> int:
    """Disables generated Dokka anchors whose local page targets are absent from the published site."""
    site_root = site_root.resolve()
    dokka_root = site_root / "dokka"
    if not dokka_root.is_dir():
        return 0

    disabled_total = 0
    for html_file in dokka_root.rglob("*.html"):
        content = html_file.read_text(encoding="utf-8")
        disabler = _UnavailableLinkDisabler(site_root, html_file.resolve())
        disabler.feed(content)
        if disabler.disabled_count:
            html_file.write_text("".join(disabler.parts), encoding="utf-8")
            disabled_total += disabler.disabled_count
    return disabled_total


def find_broken_local_links(site_root: Path) -> list[str]:
    """Returns generated local file links and non-Dokka anchors that do not resolve."""
    site_root = site_root.resolve()
    parsed_pages: dict[Path, _LocalLinkParser] = {}
    for html_file in site_root.rglob("*.html"):
        resolved_file = html_file.resolve()
        parser = _LocalLinkParser()
        parser.feed(resolved_file.read_text(encoding="utf-8"))
        parsed_pages[resolved_file] = parser

    broken_links: list[str] = []
    for html_file, parser in parsed_pages.items():
        for link in parser.links:
            parsed_url = urlsplit(link)
            if parsed_url.scheme or parsed_url.netloc:
                continue

            relative_path = unquote(parsed_url.path)
            target = (site_root / relative_path.lstrip("/")) if relative_path.startswith("/") else (
                html_file.parent / relative_path
            )
            if not relative_path:
                target = html_file
            target = target.resolve()
            try:
                target.relative_to(site_root)
            except ValueError:
                broken_links.append(f"{html_file.relative_to(site_root)} -> {link} (outside site root)")
                continue

            if target.is_dir():
                target = (target / "index.html").resolve()
            if not target.exists():
                broken_links.append(f"{html_file.relative_to(site_root)} -> {link}")
                continue

            source_is_dokka = "dokka" in html_file.relative_to(site_root).parts
            target_is_dokka = "dokka" in target.relative_to(site_root).parts
            if parsed_url.fragment and target in parsed_pages and not source_is_dokka and not target_is_dokka:
                if unquote(parsed_url.fragment) not in parsed_pages[target].anchors:
                    broken_links.append(f"{html_file.relative_to(site_root)} -> {link} (missing anchor)")

    return broken_links


def validate_changelog_release(changelog_md: str, version: str) -> None:
    """Fails when the latest tagged release is not the first release in the changelog."""
    first_release = re.search(r"^## ([^\r\n]+)$", changelog_md, re.MULTILINE)
    if first_release is None or not first_release.group(1).startswith(f"{version} ("):
        raise ValueError(f"CHANGELOG.md must start with the latest release {version}.")


def convert_markdown_to_simple_html(markdown_text: str, repo_base_url: str | None = None) -> str:
    """Converts markdown (headings, code blocks, lists, links, tables, hr, paragraphs) into valid HTML."""
    lines = markdown_text.splitlines()
    html_lines: list[str] = []
    in_code_block = False
    code_lang = ""
    in_list = False
    in_table = False

    for line in lines:
        if line.startswith("```"):
            if in_table:
                html_lines.append("</tbody></table></div>")
                in_table = False
            if in_code_block:
                if code_lang == "mermaid":
                    html_lines.append("</pre>")
                else:
                    html_lines.append("</code></pre>")
                in_code_block = False
            else:
                if in_list:
                    html_lines.append("</ul>")
                    in_list = False
                code_lang = line[3:].strip().lower()
                if code_lang == "mermaid":
                    html_lines.append('<pre class="mermaid">')
                else:
                    html_lines.append(f'<pre><code class="language-{html.escape(code_lang)}">')
                in_code_block = True
            continue

        if in_code_block:
            if code_lang == "mermaid":
                html_lines.append(html.escape(line))
            else:
                html_lines.append(html.escape(line))
            continue

        stripped = line.strip()

        # Tables (e.g. | col 1 | col 2 |)
        if stripped.startswith("|") and stripped.endswith("|"):
            if in_list:
                html_lines.append("</ul>")
                in_list = False
            cells = [c.strip() for c in stripped[1:-1].split("|")]
            # Check if delimiter row (e.g. |:---|:---|)
            is_delimiter = all(re.match(r"^:?-+:?$", c) for c in cells if c)
            if is_delimiter:
                continue

            if not in_table:
                html_lines.append('<div class="table-container"><table>')
                html_lines.append("<thead><tr>")
                for cell in cells:
                    html_lines.append(f"<th>{format_inline_markdown(cell, repo_base_url)}</th>")
                html_lines.append("</tr></thead><tbody>")
                in_table = True
            else:
                html_lines.append("<tr>")
                for cell in cells:
                    html_lines.append(f"<td>{format_inline_markdown(cell, repo_base_url)}</td>")
                html_lines.append("</tr>")
            continue
        else:
            if in_table:
                html_lines.append("</tbody></table></div>")
                in_table = False

        # Lists
        if stripped.startswith("- ") or stripped.startswith("* "):
            if not in_list:
                html_lines.append("<ul>")
                in_list = True
            item_text = stripped[2:]
            html_lines.append(f"<li>{format_inline_markdown(item_text, repo_base_url)}</li>")
            continue
        else:
            if in_list and stripped == "":
                html_lines.append("</ul>")
                in_list = False

        # Horizontal rules
        if re.match(r"^(?:---|\*\*\*|___)\s*$", stripped):
            if in_list:
                html_lines.append("</ul>")
                in_list = False
            html_lines.append("<hr/>")
            continue

        # Headings
        if line.startswith("# "):
            heading = line[2:]
            html_lines.append(f'<h1 id="{markdown_heading_slug(heading)}">{format_inline_markdown(heading, repo_base_url)}</h1>')
        elif line.startswith("## "):
            heading = line[3:]
            html_lines.append(f'<h2 id="{markdown_heading_slug(heading)}">{format_inline_markdown(heading, repo_base_url)}</h2>')
        elif line.startswith("### "):
            heading = line[4:]
            html_lines.append(f'<h3 id="{markdown_heading_slug(heading)}">{format_inline_markdown(heading, repo_base_url)}</h3>')
        elif line.startswith("#### "):
            heading = line[5:]
            html_lines.append(f'<h4 id="{markdown_heading_slug(heading)}">{format_inline_markdown(heading, repo_base_url)}</h4>')
        elif stripped == "":
            html_lines.append("<br/>")
        elif stripped.startswith("<p align=") or stripped == "</p>" or stripped.startswith("<img ") or stripped.startswith("<div ") or stripped == "</div>":
            # Allow raw HTML blocks through without escaping or p wrapping
            html_lines.append(stripped)
        else:
            html_lines.append(f"<p>{format_inline_markdown(line, repo_base_url)}</p>")

    if in_code_block:
        if code_lang == "mermaid":
            html_lines.append("</pre>")
        else:
            html_lines.append("</code></pre>")
    if in_list:
        html_lines.append("</ul>")
    if in_table:
        html_lines.append("</tbody></table></div>")

    return "\n".join(html_lines)


def format_inline_markdown(text: str, repo_base_url: str | None = None) -> str:
    """Formats bold, italics, inline code, images, and links in a line of text."""
    # 1. Inline code: `code` (protect code spans first to prevent sub-parsing)
    code_spans: list[str] = []

    def save_code(m: re.Match) -> str:
        code_spans.append(f"<code>{html.escape(m.group(1))}</code>")
        return f"__CODE_SPAN_{len(code_spans)-1}__"

    text = re.sub(r"`([^`]+)`", save_code, text)

    # 2. Linked images / badges: [![alt](img_url)](target_url)
    def repl_linked_img(m: re.Match) -> str:
        alt = html.escape(m.group(1))
        img_src = html.escape(resolve_markdown_link(m.group(2), repo_base_url), quote=True)
        target_url = html.escape(resolve_markdown_link(m.group(3), repo_base_url), quote=True)
        return f'<a href="{target_url}"><img src="{img_src}" alt="{alt}" style="vertical-align: middle; max-width: 100%;" /></a>'

    text = re.sub(r"\[!\[([^\]]*)\]\(([^)]+)\)\]\(([^)]+)\)", repl_linked_img, text)

    # 3. Standalone images: ![alt](img_url)
    def repl_img(m: re.Match) -> str:
        alt = html.escape(m.group(1))
        img_src = html.escape(resolve_markdown_link(m.group(2), repo_base_url), quote=True)
        return f'<img src="{img_src}" alt="{alt}" style="vertical-align: middle; max-width: 100%;" />'

    text = re.sub(r"!\[([^\]]*)\]\(([^)]+)\)", repl_img, text)

    # 4. Markdown links: [text](url)
    def repl_link(m: re.Match) -> str:
        target_url = html.escape(resolve_markdown_link(m.group(2), repo_base_url), quote=True)
        return f'<a href="{target_url}">{m.group(1)}</a>'

    text = re.sub(r"\[([^\]]+)\]\(([^)]+)\)", repl_link, text)

    # 5. Bold: **text**
    text = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", text)

    # 6. Italics: *text* or _text_
    text = re.sub(r"(?<!\*)\*([^*]+)\*(?!\*)", r"<em>\1</em>", text)
    text = re.sub(r"(?<!\w)_([^_]+)_(?!\w)", r"<em>\1</em>", text)

    # 7. Restore protected code spans
    for i, span in enumerate(code_spans):
        text = text.replace(f"__CODE_SPAN_{i}__", span)

    return text


def format_safe_changelog_inline(text: str) -> str:
    """Formats inline code, bold, and italics safely after escaping raw HTML characters outside code spans."""
    parts = re.split(r"(`[^`]+`)", text)
    rendered: list[str] = []
    for part in parts:
        if part.startswith("`") and part.endswith("`") and len(part) >= 2:
            rendered.append(f"<code>{html.escape(part[1:-1])}</code>")
        else:
            escaped = html.escape(part)
            escaped = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", escaped)
            escaped = re.sub(r"(?<!\*)\*([^*]+)\*(?!\*)", r"<em>\1</em>", escaped)
            rendered.append(escaped)
    return "".join(rendered)


def render_changelog_html(changelog_md: str) -> str:
    """Renders CHANGELOG.md into a release-indexed HTML page with deferred off-screen rendering."""
    intro_lines: list[str] = []
    releases: list[tuple[str, str, list[str]]] = []
    current_heading: str | None = None
    current_bullets: list[str] = []

    for raw_line in changelog_md.splitlines():
        stripped = raw_line.strip()
        if stripped.startswith("# ") and current_heading is None and not intro_lines and not releases:
            continue
        if stripped.startswith("## "):
            if current_heading is not None:
                slug = re.sub(r"[^a-z0-9]+", "-", current_heading.lower()).strip("-")
                releases.append((current_heading, slug, current_bullets))
            current_heading = stripped[3:].strip()
            current_bullets = []
        elif current_heading is None:
            if stripped:
                intro_lines.append(stripped)
        elif stripped.startswith("- ") or stripped.startswith("* "):
            current_bullets.append(stripped[2:].strip())

    if current_heading is not None:
        slug = re.sub(r"[^a-z0-9]+", "-", current_heading.lower()).strip("-")
        releases.append((current_heading, slug, current_bullets))

    html_parts: list[str] = ["<h1>Release Changelog</h1>"]
    if intro_lines:
        html_parts.append(f"<p>{format_safe_changelog_inline(' '.join(intro_lines))}</p>")

    if releases:
        toc_links = []
        for heading, slug, _ in releases:
            label = heading.split(" ", 1)[0]
            toc_links.append(f'<a class="badge changelog-pill" href="#{html.escape(slug)}">{html.escape(label)}</a>')
        html_parts.append(f'<nav class="changelog-toc" aria-label="Release versions">{"".join(toc_links)}</nav>')

    for idx, (heading, slug, bullets) in enumerate(releases):
        deferred_cls = " changelog-release-deferred" if idx >= 3 else ""
        html_parts.append(f'<section id="{html.escape(slug)}" class="changelog-release{deferred_cls}">')
        html_parts.append(f"<h2>{format_safe_changelog_inline(heading)}</h2>")
        if bullets:
            html_parts.append("<ul>")
            for bullet in bullets:
                html_parts.append(f"<li>{format_safe_changelog_inline(bullet)}</li>")
            html_parts.append("</ul>")
        html_parts.append("</section>")

    return "\n".join(html_parts)


def wrap_with_material_layout(
    title: str,
    body_content: str,
    base_prefix: str,
    version: str,
    current_nav: str = "",
) -> str:
    """Wraps body HTML in the standard Material 3 themed frame."""
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>{html.escape(title)} - AI Job Search & Application OS</title>
  <link rel="icon" type="image/svg+xml" href="{base_prefix}favicon.svg">
  <link rel="alternate icon" type="image/x-icon" href="{base_prefix}favicon.ico">
  <link rel="stylesheet" href="{base_prefix}css/material3-tokens.css">
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link href="https://fonts.googleapis.com/css2?family=Inconsolata:wght@400;600;700&display=swap" rel="stylesheet">
  <style>
    * {{ box-sizing: border-box; margin: 0; padding: 0; }}
    body {{
      font-family: var(--md-sys-font-body);
      background-color: var(--md-sys-color-background);
      color: var(--md-sys-color-on-background);
      line-height: 1.6;
    }}
    header.app-bar {{
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 1rem 2rem;
      background-color: var(--md-sys-color-surface-container);
      border-bottom: 1px solid var(--md-sys-color-outline-variant);
      position: sticky;
      top: 0;
      z-index: 100;
    }}
    .brand {{
      display: flex;
      align-items: center;
      gap: 0.75rem;
      font-family: var(--md-sys-font-heading);
      font-weight: 700;
      font-size: 1.25rem;
      color: var(--md-sys-color-primary);
      text-decoration: none;
    }}
    .badge {{
      display: inline-block;
      padding: 0.2rem 0.6rem;
      border-radius: var(--md-sys-shape-corner-full);
      font-size: 0.75rem;
      font-weight: 600;
      font-family: var(--md-sys-font-code);
      background-color: var(--md-sys-color-primary-container);
      color: var(--md-sys-color-on-primary-container);
    }}
    nav.app-nav {{
      display: flex;
      align-items: center;
      gap: 1.25rem;
    }}
    nav.app-nav a {{
      color: var(--md-sys-color-on-surface);
      text-decoration: none;
      font-weight: 500;
      font-size: 0.95rem;
    }}
    nav.app-nav a:hover, nav.app-nav a.active {{
      color: var(--md-sys-color-primary);
    }}
    .theme-toggle {{
      background: none;
      border: 1px solid var(--md-sys-color-outline-variant);
      color: var(--md-sys-color-on-surface);
      padding: 0.4rem 0.8rem;
      border-radius: var(--md-sys-shape-corner-small);
      cursor: pointer;
      font-family: var(--md-sys-font-code);
      font-size: 0.85rem;
    }}
    main.doc-content {{
      max-width: 980px;
      margin: 2rem auto 4rem;
      padding: 2.5rem;
      background-color: var(--md-sys-color-surface-container-lowest);
      border: 1px solid var(--md-sys-color-outline-variant);
      border-radius: var(--md-sys-shape-corner-medium);
      box-shadow: var(--md-sys-elevation-1);
    }}
    main.doc-content h1, main.doc-content h2, main.doc-content h3 {{
      font-family: var(--md-sys-font-heading);
      color: var(--md-sys-color-primary);
      margin-top: 1.5rem;
      margin-bottom: 0.75rem;
    }}
    main.doc-content h1 {{ font-size: 2.2rem; border-bottom: 1px solid var(--md-sys-color-outline-variant); padding-bottom: 0.5rem; }}
    main.doc-content h2 {{ font-size: 1.6rem; border-bottom: 1px solid var(--md-sys-color-outline-variant); padding-bottom: 0.35rem; }}
    main.doc-content h3 {{ font-size: 1.25rem; }}
    main.doc-content p {{ margin-bottom: 1rem; color: var(--md-sys-color-on-surface); }}
    main.doc-content ul {{ margin-left: 2rem; margin-bottom: 1rem; }}
    main.doc-content li {{ margin-bottom: 0.35rem; }}
    main.doc-content a {{ color: var(--md-sys-color-primary); text-decoration: underline; }}
    main.doc-content pre {{
      background-color: var(--md-sys-color-surface-container);
      padding: 1rem;
      border-radius: var(--md-sys-shape-corner-small);
      border: 1px solid var(--md-sys-color-outline-variant);
      overflow-x: auto;
      margin: 1rem 0;
      font-family: var(--md-sys-font-code);
      font-size: 0.9rem;
    }}
    main.doc-content code {{
      font-family: var(--md-sys-font-code);
      background-color: var(--md-sys-color-surface-container);
      padding: 0.15rem 0.35rem;
      border-radius: 4px;
      font-size: 0.9em;
    }}
    main.doc-content pre code {{
      background: none;
      padding: 0;
    }}
    main.doc-content hr {{
      border: none;
      border-top: 1px solid var(--md-sys-color-outline-variant);
      margin: 2rem 0;
    }}
    .table-container {{
      width: 100%;
      overflow-x: auto;
      margin: 1.5rem 0;
      border: 1px solid var(--md-sys-color-outline-variant);
      border-radius: var(--md-sys-shape-corner-small);
    }}
    main.doc-content table {{
      width: 100%;
      border-collapse: collapse;
      font-size: 0.95rem;
      text-align: left;
    }}
    main.doc-content th, main.doc-content td {{
      padding: 0.75rem 1rem;
      border-bottom: 1px solid var(--md-sys-color-outline-variant);
    }}
    main.doc-content th {{
      background-color: var(--md-sys-color-surface-container);
      color: var(--md-sys-color-primary);
      font-weight: 600;
      font-family: var(--md-sys-font-heading);
    }}
    main.doc-content tr:last-child td {{
      border-bottom: none;
    }}
    main.doc-content tr:hover td {{
      background-color: var(--md-sys-color-surface-container-high);
    }}
    pre.mermaid {{
      background: none;
      border: none;
      padding: 1.5rem 0;
      display: flex;
      justify-content: center;
    }}
    nav.changelog-toc {{
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      margin: 1.25rem 0 2rem;
    }}
    a.changelog-pill {{
      text-decoration: none;
      transition: opacity 0.15s ease;
    }}
    a.changelog-pill:hover {{
      opacity: 0.85;
    }}
    .changelog-release {{
      padding-bottom: 1.25rem;
      margin-bottom: 1.5rem;
      border-bottom: 1px solid var(--md-sys-color-outline-variant);
      scroll-margin-top: 5.5rem;
    }}
    .changelog-release:last-of-type {{
      border-bottom: none;
      margin-bottom: 0;
    }}
    .changelog-release-deferred {{
      content-visibility: auto;
      contain-intrinsic-size: auto none auto 220px;
    }}
    .navgraph-meta {{
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.75rem;
      margin: 1rem 0 1.5rem;
    }}
    .navgraph-grid {{
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
      gap: 1.5rem;
      margin-top: 1.5rem;
    }}
    .navgraph-card {{
      background-color: var(--md-sys-color-surface-container);
      border: 1px solid var(--md-sys-color-outline-variant);
      border-radius: var(--md-sys-shape-corner-medium);
      padding: 1rem;
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }}
    .navgraph-card h3 {{
      margin: 0;
      font-size: 1.05rem;
      word-break: break-word;
    }}
    .navgraph-card img {{
      width: 100%;
      height: auto;
      border-radius: var(--md-sys-shape-corner-small);
      border: 1px solid var(--md-sys-color-outline-variant);
      background-color: var(--md-sys-color-surface-container-lowest);
    }}
    .navgraph-args {{
      font-family: var(--md-sys-font-code);
      font-size: 0.8rem;
      color: var(--md-sys-color-on-surface-variant);
    }}
    footer.app-footer {{
      text-align: center;
      padding: 2.5rem 1rem;
      background-color: var(--md-sys-color-surface-container-low);
      border-top: 1px solid var(--md-sys-color-outline-variant);
      font-size: 0.9rem;
      color: var(--md-sys-color-on-surface-variant);
    }}
    footer.app-footer a {{
      color: var(--md-sys-color-primary);
      text-decoration: none;
    }}
  </style>
</head>
<body>
  <header class="app-bar">
    <a href="{base_prefix}index.html" class="brand">
      <span>AI Job Search & Application OS</span>
      <span class="badge">{html.escape(version)}</span>
    </a>
    <nav class="app-nav">
      <a href="{base_prefix}readme/index.html" class="{'active' if current_nav == 'readme' else ''}">Overview</a>
      <a href="{base_prefix}navgraph/index.html" class="{'active' if current_nav == 'navgraph' else ''}">Nav Graph</a>
      <a href="{base_prefix}dokka/index.html" class="{'active' if current_nav == 'dokka' else ''}">API Docs (Dokka)</a>
      <a href="{base_prefix}tasks/index.html" class="{'active' if current_nav == 'tasks' else ''}">Task Catalog</a>
      <a href="{base_prefix}changelog/index.html" class="{'active' if current_nav == 'changelog' else ''}">Changelog</a>
      <a href="https://github.com/fnc314/ai-job-tracker" target="_blank" rel="noopener">GitHub</a>
      <button class="theme-toggle" onclick="toggleTheme()">🌓 Theme</button>
    </nav>
  </header>

  <main class="doc-content">
    {body_content}
  </main>

  <footer class="app-footer">
    <p>
      Designed and engineered by <a href="https://www.fnc314.dev" target="_blank" rel="noopener">Franco N. Colaizzi</a> ·
      <a href="https://github.com/fnc314/ai-job-tracker" target="_blank" rel="noopener">ai-job-tracker</a> ·
      Published on <a href="https://ai-job-tracker.fnc314.dev">ai-job-tracker.fnc314.dev</a>
    </p>
  </footer>

  <script>
    function toggleTheme() {{
      const current = document.documentElement.getAttribute('data-theme');
      const next = current === 'dark' ? 'light' : 'dark';
      document.documentElement.setAttribute('data-theme', next);
      localStorage.setItem('theme', next);
    }}
    const savedTheme = localStorage.getItem('theme');
    if (savedTheme) {{
      document.documentElement.setAttribute('data-theme', savedTheme);
    }}
  </script>
  <script type="module">
    import mermaid from 'https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.esm.min.mjs';
    const isDark = document.documentElement.getAttribute('data-theme') === 'dark';
    mermaid.initialize({{ startOnLoad: true, theme: isDark ? 'dark' : 'neutral' }});
  </script>
</body>
</html>
"""


def render_navgraph_page(
    repo_root: Path,
    navgraph_dir: Path,
    output_dir: Path,
    version: str,
) -> None:
    """Renders navgraph/index.html with Mermaid topology and rendered Compose screen thumbnails."""
    import json

    source_dir = navgraph_dir
    json_candidates = ("nav-graph.json", "nav-graph-inferred.json")

    def find_graph_json(directory: Path) -> Path | None:
        for name in json_candidates:
            candidate = directory / name
            if candidate.exists():
                return candidate
        return None

    inferred_json = find_graph_json(source_dir)
    if inferred_json is None:
        fallback_dir = repo_root / "frontend" / "apps" / "android" / "build" / "navgraph"
        fallback_json = find_graph_json(fallback_dir)
        if fallback_json is not None:
            source_dir = fallback_dir
            inferred_json = fallback_json

    navgraph_dest = output_dir / "navgraph"
    navgraph_dest.mkdir(parents=True, exist_ok=True)

    if inferred_json is None or not inferred_json.exists():
        placeholder = wrap_with_material_layout(
            title="Navigation Graph & Screen Gallery",
            body_content=(
                "<h1>Navigation Graph &amp; Screen Gallery</h1>"
                "<p>Run <code>./gradlew :exportNavGraphAssets</code> to generate "
                "<code>nav-graph.json</code> and rendered Compose screen thumbnails.</p>"
            ),
            base_prefix="../",
            version=version,
            current_nav="navgraph",
        )
        (navgraph_dest / "index.html").write_text(placeholder, encoding="utf-8")
        print("⚠️ Warning: nav-graph.json not found; wrote placeholder navgraph/index.html")
        return

    graph_data = json.loads(inferred_json.read_text(encoding="utf-8"))
    download_name = inferred_json.name
    shutil.copy2(inferred_json, navgraph_dest / download_name)
    if download_name != "nav-graph-inferred.json":
        shutil.copy2(inferred_json, navgraph_dest / "nav-graph-inferred.json")

    thumbs_src = source_dir / "thumbs"
    thumbs_dest = navgraph_dest / "thumbs"
    thumbs_dest.mkdir(parents=True, exist_ok=True)
    if thumbs_src.exists():
        for png_file in thumbs_src.glob("*.png"):
            shutil.copy2(png_file, thumbs_dest / png_file.name)

    nodes = graph_data.get("nodes", [])
    edges = graph_data.get("edges", [])

    mmd_lines = ["flowchart TD"]
    node_id_map: dict[str, tuple[str, str]] = {}
    for idx, node in enumerate(nodes):
        nid = f"N{idx}"
        node_id = node.get("id", "")
        route = node.get("route", node_id.split(".")[-1])
        safe_route = route.replace('"', "'")
        is_root = "JobApplicationList" in route
        node_id_map[node_id] = (nid, route)
        if is_root:
            mmd_lines.append(f'    {nid}["★ {safe_route} (Root)"]')
        else:
            mmd_lines.append(f'    {nid}["{safe_route}"]')

    for edge in edges:
        from_info = node_id_map.get(edge.get("from", ""))
        to_info = node_id_map.get(edge.get("to", ""))
        label = edge.get("label", "").replace('"', "'")
        if from_info and to_info:
            src = from_info[0]
            dst = to_info[0]
            if label:
                mmd_lines.append(f'    {src} -->|"{label}"| {dst}')
            else:
                mmd_lines.append(f'    {src} --> {dst}')

    cards_html: list[str] = []
    for node in nodes:
        route = node.get("route", "")
        is_root = "JobApplicationList" in route
        previews = node.get("previews", [])
        pname = previews[0]["previewName"] if previews else route.replace("Key", "Preview")
        thumb_name = f"{route}_{pname}.png"
        thumb_file = thumbs_dest / thumb_name
        args = node.get("args", [])
        args_html = ""
        if args:
            arg_names = ", ".join(f"{html.escape(a.get('name', ''))}: {html.escape(a.get('type', '').split('.')[-1])}" for a in args)
            args_html = f'<div class="navgraph-args">Args: {arg_names}</div>'
        badge_html = '<span class="badge">ROOT</span>' if is_root else ""
        if thumb_file.exists():
            img_html = (
                f'<a href="thumbs/{html.escape(thumb_name)}" target="_blank" rel="noopener">'
                f'<img src="thumbs/{html.escape(thumb_name)}" alt="{html.escape(route)}" loading="lazy" />'
                f"</a>"
            )
        else:
            img_html = "<p><em>No preview rendered</em></p>"

        cards_html.append(
            f'<div class="navgraph-card">'
            f"<div>{badge_html}<h3>{html.escape(route)}</h3>{args_html}</div>"
            f"{img_html}"
            f"</div>"
        )

    body_html = f"""<h1>Navigation Graph &amp; Screen Gallery</h1>
<div class="navgraph-meta">
  <span class="badge">{len(nodes)} Destinations</span>
  <span class="badge">{len(edges)} Navigation Edges</span>
  <a href="nav-graph-inferred.json">Download nav-graph-inferred.json</a>
</div>
<h2>Flowchart Topology</h2>
<pre class="mermaid">
{html.escape(chr(10).join(mmd_lines))}
</pre>
<h2>Rendered Compose Screens</h2>
<div class="navgraph-grid">
{''.join(cards_html)}
</div>"""

    wrapped_navgraph = wrap_with_material_layout(
        title="Navigation Graph & Screen Gallery",
        body_content=body_html,
        base_prefix="../",
        version=version,
        current_nav="navgraph",
    )
    (navgraph_dest / "index.html").write_text(wrapped_navgraph, encoding="utf-8")
    print(f"✓ Rendered navgraph/index.html ({len(nodes)} nodes, {len(edges)} edges)")


def build_site(output_dir: Path, domain: str, navgraph_dir: Path) -> None:
    repo_root = Path(__file__).resolve().parent.parent
    output_dir = output_dir.resolve()
    print(f"📦 Building public documentation site into {output_dir}...")

    # Ensure output directory exists and is clean
    if output_dir.exists():
        shutil.rmtree(output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)

    version = get_current_git_version(repo_root)

    # 1. Copy CSS material tokens and favicon assets
    css_dest = output_dir / "css"
    css_dest.mkdir(parents=True, exist_ok=True)
    css_src = repo_root / "docs" / "site" / "css" / "material3-tokens.css"
    if css_src.exists():
        shutil.copy2(css_src, css_dest / "material3-tokens.css")
    else:
        print(f"⚠️ Warning: {css_src} not found.")

    for asset_name in ["favicon.svg", "favicon.ico", "apple-touch-icon.png"]:
        src_asset = repo_root / "docs" / "site" / asset_name
        if not src_asset.exists():
            src_asset = repo_root / "frontend" / "apps" / "web" / "src" / "webMain" / "resources" / asset_name
        if src_asset.exists():
            shutil.copy2(src_asset, output_dir / asset_name)
            print(f"✓ Copied {asset_name} to root")

    # 2. Render Landing Page
    landing_template = repo_root / "docs" / "site" / "templates" / "landing.html"
    if landing_template.exists():
        landing_content = landing_template.read_text(encoding="utf-8")
        landing_content = landing_content.replace("{{VERSION}}", version)
        (output_dir / "index.html").write_text(landing_content, encoding="utf-8")
        print("✓ Rendered index.html (landing page)")
    else:
        print(f"❌ Error: {landing_template} not found.")

    # 3. Render Root README.md
    readme_path = repo_root / "README.md"
    if readme_path.exists():
        readme_md = readme_path.read_text(encoding="utf-8")
        # In readme/index.html (one directory down), relative assets/ paths need ../assets/
        readme_md = readme_md.replace('src="assets/', 'src="../assets/')
        readme_html = convert_markdown_to_simple_html(readme_md, GITHUB_REPOSITORY_URL)
        wrapped_readme = wrap_with_material_layout(
            title="System Architecture & Overview",
            body_content=readme_html,
            base_prefix="../",
            version=version,
            current_nav="readme",
        )
        readme_dest = output_dir / "readme"
        readme_dest.mkdir(parents=True, exist_ok=True)
        (readme_dest / "index.html").write_text(wrapped_readme, encoding="utf-8")
        print("✓ Rendered readme/index.html")

    # 4. Copy Assets (Branding, Images, Diagrams)
    assets_src = repo_root / "assets"
    if assets_src.exists():
        assets_dest = output_dir / "assets"
        shutil.copytree(assets_src, assets_dest, dirs_exist_ok=True)
        print("✓ Copied assets/ directory to public site")

    # 5. Copy Dokka HTML & Brand Favicons
    dokka_src = repo_root / "dokka"
    if dokka_src.exists() and (dokka_src / "index.html").exists():
        dokka_dest = output_dir / "dokka"
        shutil.copytree(dokka_src, dokka_dest)

        # Replace Dokka generic logo-icon.svg with brand favicon.svg in all images/ directories
        brand_svg_src = repo_root / "docs" / "site" / "favicon.svg"
        brand_ico_src = repo_root / "docs" / "site" / "favicon.ico"
        brand_apple_src = repo_root / "docs" / "site" / "apple-touch-icon.png"

        if brand_svg_src.exists():
            for img_dir in dokka_dest.rglob("images"):
                if img_dir.is_dir():
                    shutil.copy2(brand_svg_src, img_dir / "logo-icon.svg")
                    shutil.copy2(brand_svg_src, img_dir / "favicon.svg")
                    if brand_ico_src.exists():
                        shutil.copy2(brand_ico_src, img_dir / "favicon.ico")
                    if brand_apple_src.exists():
                        shutil.copy2(brand_apple_src, img_dir / "apple-touch-icon.png")

        # Also inject brand favicon link tags into all HTML files in dokka
        for html_file in dokka_dest.rglob("*.html"):
            content = html_file.read_text(encoding="utf-8")
            if "images/logo-icon.svg" in content:
                match = re.search(r'var pathToRoot = "([^"]*)";', content)
                prefix = match.group(1) if match else ""
                favicon_tags = [f'<link rel="icon" type="image/svg+xml" href="{prefix}images/logo-icon.svg">']
                if brand_ico_src.exists():
                    favicon_tags.append(
                        f'<link rel="alternate icon" type="image/x-icon" href="{prefix}images/favicon.ico">'
                    )
                if brand_apple_src.exists():
                    favicon_tags.append(f'<link rel="apple-touch-icon" href="{prefix}images/apple-touch-icon.png">')
                content = re.sub(
                    r'<link href="[^"]*images/logo-icon\.svg" rel="icon" type="image/svg">',
                    "\n    ".join(favicon_tags),
                    content,
                )
                html_file.write_text(content, encoding="utf-8")

        print("✓ Copied aggregated Dokka documentation with brand favicons to dokka/")
    else:
        print(f"⚠️ Warning: root dokka/ directory not found or empty at {dokka_src}.")
        # Create placeholder
        dokka_dest = output_dir / "dokka"
        dokka_dest.mkdir(parents=True, exist_ok=True)
        placeholder = wrap_with_material_layout(
            title="Dokka Documentation",
            body_content="<h1>Dokka Documentation</h1><p>Run <code>mise run docs:generate</code> to populate the full multiplatform KDocs.</p>",
            base_prefix="../",
            version=version,
            current_nav="dokka",
        )
        (dokka_dest / "index.html").write_text(placeholder, encoding="utf-8")

    # 5. Render Mise Task Reference
    tasks_src = repo_root / "docs" / "mise"
    tasks_dest = output_dir / "tasks"
    tasks_dest.mkdir(parents=True, exist_ok=True)
    task_files = sorted(tasks_src.glob("*.md")) if tasks_src.exists() else []

    task_index_items = []
    for tf in task_files:
        content = tf.read_text(encoding="utf-8")
        html_body = convert_markdown_to_simple_html(content, GITHUB_REPOSITORY_URL)
        task_out = wrap_with_material_layout(
            title=f"Task: {tf.stem}",
            body_content=html_body,
            base_prefix="../",
            version=version,
            current_nav="tasks",
        )
        out_file = tasks_dest / f"{tf.stem}.html"
        out_file.write_text(task_out, encoding="utf-8")
        task_index_items.append(f'<li><a href="{tf.stem}.html"><strong>{tf.stem}</strong></a></li>')

    task_catalog_body = f"""<h1>Mise Task Catalog</h1>
<p>The workspace uses <strong>Mise</strong> for unified task automation across all subprojects, build tools, tests, and cloud deployments.</p>
<h2>All Registered Tasks ({len(task_files)})</h2>
<ul>
{''.join(task_index_items)}
</ul>
"""
    task_index_html = wrap_with_material_layout(
        title="Task Catalog",
        body_content=task_catalog_body,
        base_prefix="../",
        version=version,
        current_nav="tasks",
    )
    (tasks_dest / "index.html").write_text(task_index_html, encoding="utf-8")
    print(f"✓ Rendered {len(task_files)} task doc pages into tasks/")

    # 6. Render Release Changelog
    changelog_src = repo_root / "CHANGELOG.md"
    changelog_dest = output_dir / "changelog"
    changelog_dest.mkdir(parents=True, exist_ok=True)
    if changelog_src.exists():
        changelog_md = changelog_src.read_text(encoding="utf-8")
        validate_changelog_release(changelog_md, version)
        changelog_body = render_changelog_html(changelog_md)
        release_slug = re.sub(r"[^a-z0-9]+", "-", version.lower()).strip("-")
        if f'id="{release_slug}' not in changelog_body:
            raise ValueError(f"Rendered changelog is missing the latest release {version}.")
    else:
        changelog_body = "<h1>Release Changelog</h1><p>No CHANGELOG.md found.</p>"
    wrapped_changelog = wrap_with_material_layout(
        title="Release Changelog",
        body_content=changelog_body,
        base_prefix="../",
        version=version,
        current_nav="changelog",
    )
    (changelog_dest / "index.html").write_text(wrapped_changelog, encoding="utf-8")
    print("✓ Rendered changelog/index.html")

    # 7. Render Navigation Graph & Screen Gallery
    render_navgraph_page(repo_root, navgraph_dir.resolve(), output_dir, version)

    # 8. Inject CNAME & .nojekyll
    if domain:
        (output_dir / "CNAME").write_text(f"{domain}\n", encoding="utf-8")
        print(f"✓ Configured CNAME with {domain}")

    (output_dir / ".nojekyll").touch()
    print("✓ Created .nojekyll")

    disabled_dokka_links = disable_missing_dokka_links(output_dir)
    if disabled_dokka_links:
        print(f"⚠️ Disabled {disabled_dokka_links} Dokka links whose page targets are missing")

    broken_links = find_broken_local_links(output_dir)
    if broken_links:
        samples = "\n".join(broken_links[:20])
        raise ValueError(f"Generated site contains {len(broken_links)} broken local links:\n{samples}")
    print("✓ Verified generated local links")

    print(f"\n🎉 Successfully assembled public site at {output_dir}")


def main() -> None:
    parser = argparse.ArgumentParser(description="Assemble documentation site for GitHub Pages.")
    parser.add_argument(
        "--output",
        default="build/gh-pages",
        help="Target output directory (default: build/gh-pages)",
    )
    parser.add_argument(
        "--domain",
        default="ai-job-tracker.fnc314.dev",
        help="Custom CNAME domain (default: ai-job-tracker.fnc314.dev)",
    )
    parser.add_argument(
        "--navgraph-dir",
        default="build/docs/navgraph",
        help="Directory containing nav-graph-inferred.json and thumbs/ (default: build/docs/navgraph)",
    )
    args = parser.parse_args()
    build_site(Path(args.output), args.domain, Path(args.navgraph_dir))


if __name__ == "__main__":
    main()
