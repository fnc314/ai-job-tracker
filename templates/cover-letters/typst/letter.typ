// ==============================================================================
// Tech Minimalist Cover Letter Template (Typst)
// Powered by shared design tokens in ../../typst/tokens.typ
// Supports `prominent-color` override for employer brand matching.
// ==============================================================================

#import "../../typst/tokens.typ": accessible-prominent, colors, fonts, spacing, type-scale

#let cover-letter(
  name: "",
  role: "",
  contact: (),
  recipient: (),
  date: datetime.today().display("[month repr:long] [day], [year]"),
  prominent-color: colors.prominent,
  body
) = {
  let safe-prominent = accessible-prominent(prominent-color)
  set document(title: name + " - Cover Letter", author: name)
  set page(
    paper: "us-letter",
    margin: (x: 0.65in, top: 0.5in, bottom: 0.55in),
  )

  set text(
    font: fonts.sans,
    size: type-scale.body-letter,
    fill: colors.text-strong,
  )

  set par(leading: spacing.leading-letter, spacing: spacing.letter-line)
  set list(marker: [•], spacing: spacing.letter-half-line, indent: 6pt)
  show list: it => block(above: spacing.letter-line, below: spacing.letter-line, it)

  show link: it => underline(stroke: 0.6pt + colors.link)[#text(fill: colors.link, it.body)]

  // Header Block (matching resume.typ, no horizontal rule below header)
  align(center)[
    #stack(
      dir: ttb,
      text(weight: "bold", size: type-scale.name, fill: safe-prominent)[#name],
      v(spacing.header-name-gap),
      ..(if role != "" {
        (
          text(weight: "bold", size: type-scale.role-banner, fill: colors.text-muted)[#role],
          v(spacing.header-role-gap),
        )
      } else { () }),
      text(size: type-scale.contact, fill: colors.text-subtle)[
        #contact.join("  |  ")
      ],
    )
  ]
  v(spacing.section-above)

  // Date & Recipient
  block(above: 0pt, below: spacing.paragraph-gap)[
    #text(weight: "bold", size: type-scale.meta, fill: safe-prominent)[#date]
  ]

  if recipient.len() > 0 [
    #block(above: 0pt, below: spacing.section-above)[
      #for line in recipient [
        #text(size: type-scale.body-letter, fill: colors.text-muted)[#line]\
      ]
    ]
  ]

  body
}
