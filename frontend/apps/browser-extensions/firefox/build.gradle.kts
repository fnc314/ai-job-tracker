plugins {
  alias(tools.plugins.projects.browser.extension)
}

browserExtension {
  targetName.set("firefox")
  storefrontName.set("Mozilla Add-ons (AMO)")
  archiveExtension.set("xpi")
  extensionVersion.set(local.versions.version)
  browserSpecificManifestBlock.set(
    """
      "browser_specific_settings": {
        "gecko": { "id": "ai-job-tracker@fnc314.dev", "strict_min_version": "109.0" }
      },
      "permissions": ["activeTab", "storage"],
      "background": { "scripts": ["background.js"], "type": "module" },
      "sidebar_action": { "default_title": "AI Job Tracker", "default_panel": "sidepanel.html" },
    """.trimIndent(),
  )
  requiredPublishEnvVars.set(
    listOf(
      "AMO_JWT_ISSUER",
      "AMO_JWT_SECRET",
    ),
  )
}
