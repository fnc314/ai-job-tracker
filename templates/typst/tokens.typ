// ==============================================================================
// Shared Typography, Color & Spacing Design Tokens (Typst)
// Single source of truth for both CV (resume.typ) and Cover Letter (letter.typ).
// ==============================================================================

// WCAG AA Accessible Brand Color Enforcement (against white #FFFFFF background)
// Automatically darkens any bright brand color until it meets >= 4.5:1 contrast
// while preserving hue saturation (avoiding tired grays/blacks).
#let _linearize(c) = {
  if c <= 0.04045 { c / 12.92 } else { calc.pow((c + 0.055) / 1.055, 2.4) }
}

#let _rel-luminance(col) = {
  let (r, g, b, _) = col.rgb().components()
  0.2126 * _linearize(r / 100%) + 0.7152 * _linearize(g / 100%) + 0.0722 * _linearize(b / 100%)
}

#let accessible-prominent(brand-color, min-contrast: 4.5) = {
  let candidate = brand-color
  // Iteratively darken in small steps until WCAG AA (4.5:1 on white) is satisfied
  for _ in range(0, 18) {
    let lum = _rel-luminance(candidate)
    let contrast = (1.0 + 0.05) / (lum + 0.05)
    if contrast >= min-contrast {
      return candidate
    }
    candidate = candidate.darken(8%)
  }
  candidate
}

#let colors = (
  prominent: rgb("#1E3A8A"),   // Default brand/accent color (overridable per employer)
  link: rgb("#2563EB"),        // Dedicated accessible link color (independent of prominent)
  text-strong: rgb("#111827"), // Slate Black (role titles, primary body)
  text-body: rgb("#1F2937"),   // Charcoal (body paragraphs, bullets)
  text-muted: rgb("#374151"),  // Muted Gray (subtitle, summaries, recipient)
  text-subtle: rgb("#4B5563"), // Subtle Gray (contact line)
  divider: rgb("#94A3B8"),     // Clearly visible slate divider rule for CV sections
  separator: rgb("#9CA3AF"),   // Vertical pipe separator
  accent-rail: rgb("#CBD5E1"), // Left rail for nested client engagements
)

#let fonts = (
  sans: ("Helvetica Neue", "Arial"),
)

// Canonical Vertical Spacing Hierarchy (strictly ordered):
//   section-above (16pt) > entry-gap (11pt) > block-gap (7pt) > item-gap (3pt) > title-to-content (2pt)
#let spacing = (
  // 1. LARGEST: Above major blue section titles (TECHNICAL SKILLS, PROFESSIONAL EXPERIENCE, EDUCATION)
  section-above: 16pt,
  // 2. SECOND LARGEST: Between distinct role / client engagement entries (and major cover letter sections)
  entry-gap: 11pt,
  // 3. MEDIUM: Between body paragraphs / cover letter blocks
  paragraph-gap: 8pt,
  // 4. SMALL: Between list bullets or skill rows
  item-gap: 3pt,
  // 5. SMALLEST: Immediately below any title/heading and its following content
  title-to-content: 2pt,
  // Header internal rhythm: doubled spacing between Name -> Role -> Contact, tight divider below
  header-name-gap: 4pt,
  header-role-gap: 6pt,
  header-rule-gap: 1pt,
  // Line leading for clean readability
  leading-cv: 0.55em,
  leading-letter: 0.65em,
  // Cover letter rhythm: 1 full body line (~1.65em) between paragraphs & around lists; 1/2 line between bullets
  letter-line: 1.65em,
  letter-half-line: 0.825em,
)

#let type-scale = (
  name: 19pt,
  role-banner: 11pt,
  section-heading: 10.8pt,
  entry-title: 10pt,
  client-title: 9.6pt,
  body-cv: 9.2pt,
  body-letter: 9.8pt,
  meta: 9pt,
  client-meta: 8.8pt,
  contact: 8.8pt,
)
