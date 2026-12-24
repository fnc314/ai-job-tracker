plugins {
  alias(tools.plugins.projects.browser.extension)
}

browserExtension {
  targetName.set("safari")
  storefrontName.set("Mac App Store (Safari WebExtension)")
  archiveExtension.set("zip")
  extensionVersion.set(local.versions.version)
  browserSpecificManifestBlock.set(
    """
      "permissions": ["activeTab", "storage"],
      "background": { "service_worker": "background.js", "type": "module" },
    """.trimIndent(),
  )
  requiredPublishEnvVars.set(
    listOf(
      "APPLE_TEAM_ID",
      "ASC_API_KEY_ID",
    ),
  )
}
