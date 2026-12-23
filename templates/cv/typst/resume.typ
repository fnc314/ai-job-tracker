// ==============================================================================
// Tech Minimalist CV Template (Typst)
// Powered by shared design tokens in ../../typst/tokens.typ
// Supports `prominent-color` override for employer brand matching.
// ==============================================================================

#import "../../typst/tokens.typ": accessible-prominent, colors, fonts, spacing, type-scale

#let active-prominent = state("prominent-color", colors.prominent)

#let resume(
  name: "",
  role: "",
  contact: (),
  profile: none,
  prominent-color: colors.prominent,
  body
) = {
  let safe-prominent = accessible-prominent(prominent-color)
  active-prominent.update(safe-prominent)

  set document(title: name + " - " + role, author: name)
  set page(
    paper: "us-letter",
    margin: (x: 0.5in, top: 0.45in, bottom: 0.45in),
  )

  set text(
    font: fonts.sans,
    size: type-scale.body-cv,
    fill: colors.text-strong,
  )

  set par(leading: spacing.leading-cv, spacing: spacing.paragraph-gap)
  show link: it => underline(stroke: 0.6pt + colors.link)[#text(fill: colors.link, it.body)]

  // Section Heading: LARGEST gap above (section-above), clearly visible rule hugging title, SMALLEST gap below
  show heading.where(level: 1): it => block(
    width: 100%,
    above: spacing.section-above,
    below: spacing.title-to-content,
    sticky: true,
  )[
    #stack(
      dir: ttb,
      spacing: 2pt,
      text(
        font: fonts.sans,
        weight: "bold",
        size: type-scale.section-heading,
        fill: safe-prominent,
        tracking: 0.08em,
      )[#upper(it.body)],
      line(length: 100%, stroke: 0.85pt + colors.divider),
    )
  ]

  // Header block (no horizontal rule below header)
  align(center)[
    #block(below: spacing.header-name-gap)[
      #text(weight: "bold", size: type-scale.name, fill: safe-prominent)[#name]
    ]
    #if role != "" [
      #block(below: spacing.header-role-gap)[
        #text(weight: "bold", size: type-scale.role-banner, fill: colors.text-muted)[#role]
      ]
    ]
    #text(size: type-scale.contact, fill: colors.text-subtle)[
      #contact.join("  |  ")
    ]
  ]

  if profile != none [
    #v(spacing.section-above)
    #block(above: 0pt, below: 0pt)[
      #text(size: type-scale.body-cv, fill: colors.text-body)[#profile]
    ]
  ]

  body
}

// Top-level job / role entry
#let role-entry(
  title: "",
  company: "",
  location: "",
  dates: "",
  summary: none,
  bullets: (),
  first: false,
) = context {
  let accent = active-prominent.get()
  block(
    width: 100%,
    above: if first { spacing.title-to-content } else { spacing.entry-gap },
    below: 0pt,
  )[
    #grid(
      columns: (1fr, auto),
      align: (left, right),
      [
        #text(weight: "bold", size: type-scale.entry-title, fill: colors.text-strong)[#title]
        #text(fill: colors.separator)[  |  ]
        #text(weight: "bold", size: type-scale.entry-title, fill: accent)[#company]
      ],
      [
        #text(weight: "bold", size: type-scale.meta, fill: colors.text-strong)[#dates]
        #if location != "" [
          #text(fill: colors.separator)[  |  ]
          #text(weight: "bold", size: type-scale.meta, fill: accent)[#location]
        ]
      ]
    )
    #if summary != none [
      #v(spacing.title-to-content, weak: true)
      #block(above: 0pt, below: 0pt)[
        #text(style: "italic", size: type-scale.body-cv, fill: colors.text-muted)[#summary]
      ]
    ]
    #if bullets.len() > 0 [
      #v(spacing.title-to-content, weak: true)
      #list(
        marker: [•],
        spacing: spacing.item-gap,
        ..bullets.map(b => text(size: type-scale.body-cv, fill: colors.text-body)[#b])
      )
    ]
  ]
}

// Nested client engagement (for consulting tenures)
#let client-engagement(
  title: "",
  client: "",
  location: "",
  dates: "",
  summary: none,
  bullets: ()
) = context {
  let accent = active-prominent.get()
  block(
    width: 100%,
    inset: (left: 10pt),
    stroke: (left: 1.5pt + colors.accent-rail),
    above: spacing.entry-gap,
    below: 0pt,
    breakable: false,
  )[
    #grid(
      columns: (1fr, auto),
      align: (left, right),
      [
        #text(weight: "bold", size: type-scale.client-title, fill: colors.text-strong)[#title]
        #text(fill: colors.separator)[  |  ]
        #text(weight: "bold", size: type-scale.client-title, fill: accent)[#client]
      ],
      [
        #text(weight: "bold", size: type-scale.client-meta, fill: colors.text-strong)[#dates]
        #if location != "" [
          #text(fill: colors.separator)[  |  ]
          #text(weight: "bold", size: type-scale.client-meta, fill: accent)[#location]
        ]
      ]
    )
    #if summary != none [
      #v(spacing.title-to-content, weak: true)
      #block(above: 0pt, below: 0pt)[
        #text(style: "italic", size: type-scale.body-cv, fill: colors.text-muted)[#summary]
      ]
    ]
    #if bullets.len() > 0 [
      #v(spacing.title-to-content, weak: true)
      #list(
        marker: [•],
        spacing: spacing.item-gap,
        ..bullets.map(b => text(size: type-scale.body-cv, fill: colors.text-body)[#b])
      )
    ]
  ]
}

// Reusable education entry
#let education-entry(
  degree: "",
  institution: "",
  location: "",
  date: "",
  first: false,
) = context {
  let accent = active-prominent.get()
  block(
    width: 100%,
    above: if first { spacing.title-to-content } else { spacing.item-gap },
    below: 0pt,
  )[
    #grid(
      columns: (1fr, auto),
      align: (left, right),
      [
        #text(weight: "bold", size: type-scale.entry-title, fill: colors.text-strong)[#degree]
        #text(fill: colors.separator)[  |  ]
        #text(weight: "bold", size: type-scale.entry-title, fill: accent)[#institution]
      ],
      [
        #text(weight: "bold", size: type-scale.meta, fill: colors.text-strong)[#date]
        #if location != "" [
          #text(fill: colors.separator)[  |  ]
          #text(weight: "bold", size: type-scale.meta, fill: accent)[#location]
        ]
      ]
    )
  ]
}

// Reusable skill category entry
#let skill-entry(category: "", skills: "", first: false) = {
  block(
    above: if first { spacing.title-to-content } else { spacing.item-gap },
    below: 0pt,
  )[
    #text(weight: "bold", size: type-scale.body-cv, fill: colors.text-strong)[#category:]
    #h(4pt)
    #text(size: type-scale.body-cv, fill: colors.text-muted)[#skills]
  ]
}
