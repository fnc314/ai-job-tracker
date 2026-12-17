# MCP Server Curation

This document is a repository-specific recommendation, not an active MCP configuration. Do not copy credentials or server settings into the repository; choose and configure servers in the client-specific configuration that you use. No global or client configuration is modified by this recommendation.

## Keep

| Server | Why it serves this repository |
| --- | --- |
| `gmail` | Supports the job-application email synchronization and follow-up workflows. |
| `composio` | Connects the workflow to external services used for job-search operations and integrations. |
| `firecrawl` | Supports job-posting discovery, scraping, and company research. |
| `tavily` | Provides web search for job and company research. |
| `google-developer-knowledge` | Supplies authoritative Android, Firebase, and Google Cloud documentation relevant to the Kotlin and Firebase stack. |
| `kotzilla` | Supports diagnosis and runtime observability for the repository's Koin-based dependency injection. |
| `jetbrains_air_ide` | Provides local JetBrains IDE context for repository development and inspection. |

## Situational

| Server | When to use it |
| --- | --- |
| `chrome-devtools-mcp` | Enable when debugging browser-based reports, documentation, or frontend behavior; it is not needed for routine tracker and backend work. |

## Drop

| Server | Why |
| --- | --- |
| `google-cloud-developer_developer-knowledge` | Duplicates the Google Developer Knowledge server; keep the single `google-developer-knowledge` entry instead. |
