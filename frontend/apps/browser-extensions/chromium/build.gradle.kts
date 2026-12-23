plugins {
  alias(tools.plugins.projects.browser.extension)
}

browserExtension {
  targetName.set("chromium")
  storefrontName.set("Chrome Web Store")
  archiveExtension.set("zip")
  extensionVersion.set(local.versions.version)
  browserSpecificManifestBlock.set(
    """
      "permissions": ["activeTab", "sidePanel", "storage"],
      "background": { "service_worker": "background.js", "type": "module" },
      "side_panel": { "default_path": "sidepanel.html" },
    """.trimIndent(),
  )
  requiredPublishEnvVars.set(
    listOf(
      "CHROME_EXTENSION_ID",
      "CHROME_CLIENT_ID",
      "CHROME_CLIENT_SECRET",
      "CHROME_REFRESH_TOKEN",
    ),
  )
}
