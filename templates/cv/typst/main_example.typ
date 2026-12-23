#import "resume.typ": resume, role-entry, client-engagement, education-entry, skill-entry

#show: resume.with(
  name: "FRANCO N. COLAIZZI",
  role: "Principal Android Software Engineer",
  contact: (
    "Pittsburgh, PA",
    "412-721-9550",
    link("mailto:fnc314@fnc314.dev")[fnc314\@fnc314.dev],
    link("https://www.fnc314.dev")[www.fnc314.dev],
    link("https://blog.fnc314.dev")[blog.fnc314.dev],
    link("https://linkedin.com/in/fnc314")[linkedin.com/in/fnc314],
  ),
  profile: [
    Principal Android Software Engineer with 10+ years of experience defining technical strategy and architecture for large-scale mobile platforms. Proven track record of leading cross-functional teams through major architectural transformations across Android and distributed backend systems. Trusted by leadership to foster engineering excellence, standardize best practices, reduce technical debt, and align technical initiatives with business value.
  ]
)

= Technical Skills

#skill-entry(
  first: true,
  category: "Programming Languages",
  skills: "Kotlin, Java, JavaScript/TypeScript, Bash, SQL, Python"
)
#skill-entry(
  category: "Frameworks & Mobile",
  skills: "Android SDK, Jetpack Compose, Kotlin Multiplatform (KMP), Coroutines, Flow, MVI, Material 3"
)
#skill-entry(
  category: "Architecture & Systems",
  skills: "Multi-Module Architecture, Event-Sourced Systems, Design System Governance, REST, Protobuf"
)
#skill-entry(
  category: "Build & DevOps",
  skills: "Gradle (KTS/Groovy, Convention Plugins, Version Catalogs), CI/CD, GitHub Actions, DevEx Automation"
)
#skill-entry(
  category: "Cloud, Security & Platforms",
  skills: "Firebase, Google Cloud Platform (GCP), Samsung Knox, FIDO, MFA, BLE Mobile Payment Systems"
)

= Professional Experience

#role-entry(
  first: true,
  title: "Freelance Developer & Technical Author",
  company: "Independent",
  location: "Pittsburgh, PA",
  dates: "01/2026 – PRESENT",
  summary: [Operating as an independent developer and technical author, focusing on full-stack application development, open source tooling, and developer enablement.],
  bullets: (
    [Spearheaded development of a location-based social dating platform using React Native, Firebase, and Google Cloud Platform, engineering real-time data synchronization and backend service flows.],
    [Accelerated independent feature delivery and architectural prototyping using agentic AI tooling with strict deterministic output validation and Konsist architectural test suites.],
    [Authored the engineering deep-dive series "Taming the Elephant Herd" at #link("https://blog.fnc314.dev")[blog.fnc314.dev], publishing practical guidance on Gradle build optimization, monorepo governance, and DevEx.],
  )
)

#role-entry(
  title: "Director, Consulting Expert",
  company: "CGI (acquired Summa Technologies)",
  location: "Pittsburgh, PA",
  dates: "08/2014 – 01/2026",
  summary: [Joined Summa Technologies in 2014 and transitioned through its acquisition by CGI, progressing to Director, Consulting Expert. Embedded 100% with enterprise clients to lead technical architecture, mentor engineering teams, and drive platform modernization. Founded the CGI I.T. Girl Challenge, authoring foundational curriculum and onboarding community partners including Pittsburgh Public Schools.],
  bullets: ()
)

#client-engagement(
  title: "Android Mobile Project Tech Lead",
  client: "PNC Financial Services",
  location: "Pittsburgh, PA",
  dates: "01/2020 – 06/2025",
  summary: [Lead Architect for flagship Android banking application (3.5M+ MAU), designing the mobile-to-backend interface for a highly resilient, high-volume payment processing platform.],
  bullets: (
    [Modularized entire monolithic codebase from a single "god-module" into an isolated multi-module repository, reducing Gradle build times by 70% and eliminating team merge conflicts.],
    [Automated credential provisioning and developer environment verification with custom Bash tooling, slashing new developer onboarding time by 80%.],
    [Drove the end-to-end architecture and integration for in-app card payment acceptance, interfacing with paired Bluetooth Low Energy (BLE) card-readers and secure hardware SDKs.],
    [Partnered with Product and UX leadership to define multi-quarter roadmaps, strategically aligning high-impact technical debt reduction with measurable business outcomes.],
  )
)

#client-engagement(
  title: "Mobile Redesign Architect Lead",
  client: "PNC Financial Services",
  location: "Pittsburgh, PA",
  dates: "11/2023 – 06/2025",
  summary: [Led major mobile transformation instituting a 'best-practice-by-default' architecture bridging Android and distributed backend services.],
  bullets: (
    [Coordinated cross-platform Design System governance, eradicating hardcoded UI dimensions and colors by enforcing 100% semantic token compliance across all feature modules.],
    [Engineered automated Gradle module-scaffolding workflows enforcing strict naming conventions, unidirectional dependencies, and explicit API boundaries.],
    [Integrated centralized string localization workflows with automated PR policy gates connected directly to localization platforms (GL Strings / Applanga).],
  )
)

#client-engagement(
  title: "Android Security & Authentication Tech Lead",
  client: "PNC Financial Services",
  location: "Pittsburgh, PA",
  dates: "08/2019 – 01/2020",
  summary: [Architected next-generation enterprise authentication platform, successfully migrating 10M+ active users with zero downtime.],
  bullets: (
    [Pioneered Version Catalog (`libs.versions.toml`) and Kotlin DSL (`.kts`) migration, establishing a fully type-safe, reproducible build architecture.],
    [Eliminated 98% of mobile fraud vectors by modernizing cryptographic session handling and multi-factor auth integrations.],
    [Designed observability patterns to pinpoint trouble spots in user flows and streamline issue reproduction.],
  )
)

#client-engagement(
  title: "Web Development Lead",
  client: "PNC Financial Services",
  location: "Pittsburgh, PA",
  dates: "08/2017 – 08/2019",
  summary: [Guided growth and development of peer engineers with mentoring and coaching across a 25+ person organization, delivering scalable solutions during the redesign of a large-scale enterprise platform.],
  bullets: ()
)

#client-engagement(
  title: "Web Developer",
  client: "PNC Financial Services",
  location: "Pittsburgh, PA",
  dates: "08/2016 – 08/2017",
  summary: [Partnered closely with product owners and designers to architect and deliver the administration portal supporting the national rollout of the Zelle peer-to-peer payment platform.],
  bullets: ()
)

#client-engagement(
  title: "Web Developer",
  client: "PPG Industries",
  location: "Pittsburgh, PA",
  dates: "01/2015 – 08/2016",
  summary: [Reduced deployment time for brand-specific white-label applications from days to hours by streamlining deployment processes and enhancing automation tools.],
  bullets: ()
)

#client-engagement(
  title: "Android Developer",
  client: "Samsung Electronics",
  location: "Pittsburgh, PA",
  dates: "01/2015 – 08/2016",
  summary: [Designed solutions for complex, cross-system initiatives, delivering an Android FIDO authenticator proof-of-concept that spring-boarded institutional adoption of Samsung Knox and MFA.],
  bullets: ()
)

= Education

#education-entry(
  first: true,
  degree: "Bachelor of Science, Mathematics",
  institution: "University of Pittsburgh",
  location: "Pittsburgh, PA",
  date: "2011"
)

#education-entry(
  degree: "Web Development Immersive",
  institution: "General Assembly",
  location: "San Francisco, CA",
  date: "2014"
)
