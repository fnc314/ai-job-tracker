package dev.fnc314.aijobtracker.backend

import dev.fnc314.aijobtracker.backend.routes.applicationRoutes
import dev.fnc314.aijobtracker.backend.routes.artifactRoutes
import dev.fnc314.aijobtracker.backend.routes.authRoutes
import dev.fnc314.aijobtracker.backend.routes.browserExtensionRoutes
import dev.fnc314.aijobtracker.backend.routes.compilerRoutes
import dev.fnc314.aijobtracker.backend.routes.eventarcRoutes
import dev.fnc314.aijobtracker.backend.routes.notificationRoutes
import dev.fnc314.aijobtracker.backend.routes.rankingRoutes
import dev.fnc314.aijobtracker.backend.routes.remoteConfigRoutes
import dev.fnc314.aijobtracker.backend.routes.scrapingRoutes
import dev.fnc314.aijobtracker.backend.routes.settingsRoutes
import dev.fnc314.aijobtracker.backend.routes.skillRoutes
import dev.fnc314.aijobtracker.backend.routes.trackerOperationalRoutes
import dev.fnc314.aijobtracker.backend.security.ApiKeyAuthPlugin
import dev.fnc314.aijobtracker.backend.webhook.emailWebhookRoute
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import io.ktor.http.ContentType
import io.ktor.server.application.call
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing

private const val DEFAULT_PORT: Int = 8080

/**
 * Main application entry point for the backend service.
 *
 * Hosts HTTP routing for Cloud Functions/Cloud Run, webhook ingestors, and supports
 * direct CLI invocation flags for metrics recalculation, routine sweeps, and company enrichment.
 *
 * @param args Command-line execution arguments and flag directives.
 */
public fun main(args: Array<String>) {
  if (handleCliInvocation(args)) {
    return
  }

  val port = System.getenv("PORT")?.toIntOrNull() ?: DEFAULT_PORT
  embeddedServer(Netty, port = port) {
    routing {
      get("/health") {
        call.respondText(
          """{"status":"UP","service":"jobtracker-backend","port":$port}""",
          ContentType.Application.Json,
        )
      }

      emailWebhookRoute()
      authRoutes()
      notificationRoutes()
      eventarcRoutes()

      route("") {
        install(ApiKeyAuthPlugin)

        skillRoutes()
        scrapingRoutes()
        rankingRoutes()
        settingsRoutes()
        remoteConfigRoutes()
        applicationRoutes()
        browserExtensionRoutes()
        compilerRoutes()
        artifactRoutes()
        trackerOperationalRoutes()
      }
    }
  }.start(wait = true)
}

private fun handleCliInvocation(args: Array<String>): Boolean {
  val dryRun = args.contains("--dry-run")
  return when {
    args.contains("--recalculate") -> {
      val targetIndex = args.indexOf("--recalculate") + 1
      val targetCompanyId = args.getOrNull(targetIndex)?.takeIf { !it.startsWith("--") && it.isNotBlank() }
      println("Executing company metrics recalculation locally (target: ${targetCompanyId ?: "ALL"})...")
      BackendRouteErrors.executeCli("recalculation") { BackendService.recalculateCompanyMetrics(targetCompanyId) }
      true
    }

    args.contains("--enrich-batch") -> {
      println("Executing batch company enrichment locally...")
      BackendRouteErrors.executeCli("batch enrichment") { BackendService.batchEnrichCompanies() }
      true
    }

    args.contains("--emails-backfill") -> {
      println("Executing emails backfill locally (dryRun: $dryRun)...")
      BackendRouteErrors.executeCli("emails backfill") { BackendService.backfillEmails(dryRun = dryRun) }
      true
    }

    args.contains("--deduplicate-companies") -> {
      println("Executing companies deduplication locally (dryRun: $dryRun)...")
      BackendRouteErrors.executeCli("companies deduplication") { BackendService.deduplicateCompanies(dryRun = dryRun) }
      true
    }

    args.contains("--audit-companies") -> {
      println("Executing company audit locally (dryRun: $dryRun)...")
      BackendRouteErrors.executeCli("company audit") { BackendService.auditOrphanCompanies(dryRun = dryRun) }
      true
    }

    args.contains("--migrate-potentials") -> {
      println("Executing zero-app migration to potentials locally (dryRun: $dryRun)...")
      BackendRouteErrors.executeCli("migration") { BackendService.migrateZeroAppToPotentials(dryRun = dryRun) }
      true
    }

    args.contains("--import-local-scrapes") -> {
      val includeLegacy = args.contains("--include-legacy-reports")
      val summary = BackendService.importLocalScrapes(
        dryRun = dryRun,
        includeLegacyReports = includeLegacy,
      )
      println(SkillToolJson.encodeToString(summary))
      true
    }

    else -> {
      false
    }
  }
}
