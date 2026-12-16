@file:Suppress("NoUnitReturn")

package dev.fnc314.aijobtracker.backend.skills.search.core

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.types.int
import dev.fnc314.aijobtracker.backend.skills.runtime.SkillCommand
import dev.fnc314.aijobtracker.backend.skills.runtime.SkillHttpClientFactory
import dev.fnc314.aijobtracker.backend.skills.runtime.SkillOutputFormat
import dev.fnc314.aijobtracker.backend.skills.runtime.SkillOutputRenderer
import dev.fnc314.aijobtracker.backend.skills.runtime.SkillRemoteClientException
import dev.fnc314.aijobtracker.backend.skills.runtime.SkillRemoteTransportException
import dev.fnc314.aijobtracker.records.parser.PortalDetailResponseRecord
import dev.fnc314.aijobtracker.records.parser.PortalHealthReportRecord
import dev.fnc314.aijobtracker.records.parser.PortalSearchResponseRecord
import dev.fnc314.aijobtracker.records.parser.SkillToolJson
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * Reusable Clikt CLI entrypoint wrapping a [PortalSkillDescriptor] with standardized `search`,
 * `detail`, and `health` subcommands across `[local, auto, remote]` modes.
 */
public object PortalSearchCliApp {
  private const val HTTP_CLIENT_ERROR_MIN: Int = 400
  private const val HTTP_CLIENT_ERROR_MAX: Int = 499
  private const val HTTP_SERVER_ERROR_MIN: Int = 500
  private const val API_KEY_HEADER: String = "X-Api-Key"

  /**
   * Executes the Clikt CLI command tree for [descriptor] with process [args].
   *
   * @param descriptor Portal skill descriptor providing search/detail behavior.
   * @param args Command-line arguments forwarded from `main(args)`.
   */
  public fun run(descriptor: PortalSkillDescriptor, args: Array<String>): Unit {
    val root = PortalRootCommand(descriptor)
    root.subcommands(
      SearchSubcommand(descriptor),
      DetailSubcommand(descriptor),
      HealthSubcommand(descriptor),
    )
    root.main(args)
  }

  private class PortalRootCommand(descriptor: PortalSkillDescriptor) : CliktCommand(name = descriptor.slug) {
    override fun run(): Unit = Unit
  }

  private class SearchSubcommand(private val descriptor: PortalSkillDescriptor) :
    SkillCommand(commandName = "search", skillId = descriptor.id) {
    private val query: String by option("-q", "--query", help = "Search keyword query").default("")
    private val location: String by option("-l", "--location", help = "Location filter").default("")
    private val targets: List<String> by option(
      "-t",
      "--target",
      "-b",
      "--board",
      "-p",
      "--portal",
      "-c",
      "--company",
      "-a",
      "--account",
      help = "Comma-separated or repeated target boards/tenants",
    ).multiple()
    private val limit: Int by option(
      "--limit",
      help = "Maximum results to return",
    ).int().default(PortalSearchQuery.DEFAULT_LIMIT)
    private val page: Int by option("--page", help = "1-based page number").int().default(1)
    private val jobAgeDays: Int? by option("--job-age", "--jobage", help = "Maximum job age in days").int()
    private val workMode: String? by option(
      "--work-mode",
      "--remote",
      help = "Work mode filter (remote, hybrid, onsite)",
    )
    private val seniority: String? by option("--seniority", help = "Seniority facet filter")
    private val category: String? by option("--category", help = "Role category facet filter")
    private val skills: List<String> by option(
      "--skills",
      "--skill",
      help = "Comma-separated or repeated skill facets",
    ).multiple()
    private val regions: List<String> by option(
      "--regions",
      "--region",
      help = "Comma-separated or repeated region facets",
    ).multiple()
    private val countries: List<String> by option(
      "--countries",
      "--country",
      help = "Comma-separated or repeated country facets",
    ).multiple()
    private val cities: List<String> by option(
      "--cities",
      "--city",
      help = "Comma-separated or repeated city facets",
    ).multiple()

    override fun run() {
      val searchQuery = PortalSearchQuery(
        query = query,
        location = location,
        targets = splitCommaValues(targets),
        limit = limit,
        page = page,
        jobAgeDays = jobAgeDays,
        workMode = workMode,
        seniority = seniority,
        category = category,
        skills = splitCommaValues(skills),
        regions = splitCommaValues(regions),
        countries = splitCommaValues(countries),
        cities = splitCommaValues(cities),
      )

      val response = executeSafely {
        runWithMode(
          remoteCall = { baseUrl, token ->
            postRemote(
              url = "$baseUrl/skills/search/${descriptor.id.gradleModuleName}",
              apiKey = token,
              body = searchQuery,
            )
          },
          localCall = { descriptor.searchProvider(searchQuery) },
        )
      }
      printSearchResponse(response, outputFormat(), pretty)
    }

    private fun <T> executeSafely(block: () -> T): T = try {
      block()
    } catch (clientErr: SkillRemoteClientException) {
      emitErrorAndExit(code = "REMOTE_CLIENT_ERROR", message = clientErr.message ?: "Client error", retryable = false)
    } catch (transportErr: SkillRemoteTransportException) {
      emitErrorAndExit(
        code = "REMOTE_UNAVAILABLE",
        message = transportErr.message ?: "Remote unavailable",
        retryable = true,
      )
    } catch (argErr: IllegalArgumentException) {
      emitErrorAndExit(code = "INVALID_ARGUMENT", message = argErr.message ?: "Invalid arguments", retryable = false)
    } catch (stateErr: IllegalStateException) {
      emitErrorAndExit(code = "EXECUTION_ERROR", message = stateErr.message ?: "Execution failed", retryable = true)
    }
  }

  private class DetailSubcommand(private val descriptor: PortalSkillDescriptor) :
    SkillCommand(commandName = "detail", skillId = descriptor.id) {
    private val targetOption: String? by option(
      "-t",
      "--target",
      "-b",
      "--board",
      "-p",
      "--portal",
      "-c",
      "--company",
      "-a",
      "--account",
      help = "Target board slug or posting URL",
    )
    private val idOption: String? by option("--id", help = "Portal-native posting identifier")
    private val targetPos: String? by argument(name = "target", help = "Target board slug or posting URL").optional()
    private val idPos: String? by argument(name = "id", help = "Optional portal-native posting identifier").optional()

    override fun run() {
      val resolvedTarget = targetOption?.takeIf { it.isNotBlank() }
        ?: targetPos?.takeIf { it.isNotBlank() }
        ?: emitErrorAndExit(
          code = "INVALID_ARGUMENT",
          message = "Missing detail target (provide positional <target|url> or -t/--target).",
          retryable = false,
        )
      val resolvedId = idOption?.takeIf { it.isNotBlank() } ?: idPos?.takeIf { it.isNotBlank() }
      val provider = descriptor.detailProvider
      if (!descriptor.supportsDetail || provider == null) {
        emitErrorAndExit(
          code = "DETAIL_UNSUPPORTED",
          message = "Portal '${descriptor.slug}' does not support single-posting detail lookups.",
          retryable = false,
        )
      }
      val response = try {
        runWithMode(
          remoteCall = { baseUrl, token ->
            postRemote(
              url = "$baseUrl/skills/search/${descriptor.id.gradleModuleName}/detail",
              apiKey = token,
              body = PortalDetailRequest(target = resolvedTarget, id = resolvedId),
            )
          },
          localCall = { provider(resolvedTarget, resolvedId) },
        )
      } catch (clientErr: SkillRemoteClientException) {
        emitErrorAndExit(code = "REMOTE_CLIENT_ERROR", message = clientErr.message ?: "Client error", retryable = false)
      } catch (transportErr: SkillRemoteTransportException) {
        emitErrorAndExit(
          code = "REMOTE_UNAVAILABLE",
          message = transportErr.message ?: "Remote unavailable",
          retryable = true,
        )
      }
      printDetailResponse(response, outputFormat(), pretty)
    }
  }

  private class HealthSubcommand(private val descriptor: PortalSkillDescriptor) :
    SkillCommand(commandName = "health", skillId = descriptor.id) {
    override fun run() {
      val report = try {
        runWithMode(
          remoteCall = { baseUrl, token ->
            fetchRemoteHealth(baseUrl = baseUrl, apiKey = token, slug = descriptor.slug)
          },
          localCall = { PortalHealthEvaluator.evaluate(descriptor) },
        )
      } catch (clientErr: SkillRemoteClientException) {
        emitErrorAndExit(code = "REMOTE_CLIENT_ERROR", message = clientErr.message ?: "Client error", retryable = false)
      } catch (transportErr: SkillRemoteTransportException) {
        emitErrorAndExit(
          code = "REMOTE_UNAVAILABLE",
          message = transportErr.message ?: "Remote unavailable",
          retryable = true,
        )
      }
      println(SkillOutputRenderer.renderJson(report, PortalHealthReportRecord.serializer(), pretty = pretty))
    }
  }

  private suspend inline fun <reified Req, reified Res> postRemote(
    url: String,
    apiKey: String?,
    body: Req,
  ): Res = withHttpClient { client ->
    val response = client.post(url) {
      contentType(ContentType.Application.Json)
      apiKey?.takeIf { it.isNotBlank() }?.let { header(API_KEY_HEADER, it) }
      setBody(body)
    }
    verifyRemoteResponse(response)
    response.body()
  }

  private suspend fun fetchRemoteHealth(
    baseUrl: String,
    apiKey: String?,
    slug: String,
  ): PortalHealthReportRecord = withHttpClient { client ->
    val response = client.get("$baseUrl/skills/search/health?portal=$slug") {
      apiKey?.takeIf { it.isNotBlank() }?.let { header(API_KEY_HEADER, it) }
    }
    verifyRemoteResponse(response)
    response.body()
  }

  private suspend inline fun <T> withHttpClient(block: (HttpClient) -> T): T {
    val client = SkillHttpClientFactory.create()
    return try {
      block(client)
    } finally {
      client.close()
    }
  }

  private suspend fun verifyRemoteResponse(response: HttpResponse) {
    val statusCode = response.status.value
    if (statusCode in HTTP_CLIENT_ERROR_MIN..HTTP_CLIENT_ERROR_MAX) {
      throw SkillRemoteClientException(statusCode, response.bodyAsText().ifBlank { "HTTP $statusCode" })
    }
    if (statusCode >= HTTP_SERVER_ERROR_MIN) {
      throw SkillRemoteTransportException("Backend returned HTTP $statusCode: ${response.bodyAsText()}")
    }
  }

  private fun printSearchResponse(
    response: PortalSearchResponseRecord,
    format: SkillOutputFormat,
    pretty: Boolean,
  ) {
    when (format) {
      SkillOutputFormat.JSON -> {
        println(SkillOutputRenderer.renderJson(response, PortalSearchResponseRecord.serializer(), pretty))
      }

      SkillOutputFormat.TABLE -> {
        val rows = response.results.map { posting ->
          listOf(
            posting.id,
            posting.company.name,
            posting.role.title,
            posting.location.raw,
            posting.links.canonicalApply.ifBlank { posting.links.source },
          )
        }
        println(SkillOutputRenderer.renderTable(listOf("ID", "Company", "Title", "Location", "URL"), rows))
      }

      SkillOutputFormat.PLAIN -> {
        val blocks = response.results.map { posting ->
          listOf(
            "Title" to posting.role.title,
            "Company" to posting.company.name,
            "Location" to posting.location.raw,
            "URL" to posting.links.canonicalApply.ifBlank { posting.links.source },
          )
        }
        println(SkillOutputRenderer.renderPlain(blocks))
      }
    }
  }

  private fun printDetailResponse(
    response: PortalDetailResponseRecord,
    format: SkillOutputFormat,
    pretty: Boolean,
  ) {
    when (format) {
      SkillOutputFormat.JSON -> {
        println(SkillOutputRenderer.renderJson(response, PortalDetailResponseRecord.serializer(), pretty))
      }

      SkillOutputFormat.TABLE, SkillOutputFormat.PLAIN -> {
        val p = response.posting
        val block = listOf(
          listOf(
            "Title" to p.role.title,
            "Company" to p.company.name,
            "Location" to p.location.raw,
            "URL" to p.links.canonicalApply.ifBlank { p.links.source },
            "Employment" to listOf(
              response.employment.type,
              response.employment.seniority,
              response.employment.department,
            )
              .filter { it.isNotBlank() }
              .joinToString(" | "),
            "Description" to p.description,
          ),
        )
        println(SkillOutputRenderer.renderPlain(block))
      }
    }
  }

  private fun splitCommaValues(raw: List<String>): List<String> = raw.flatMap { entry -> entry.split(',') }
    .map { it.trim() }
    .filter { it.isNotEmpty() }

  /** Encodes [response] with [SkillToolJson] for unit-test serialization assertions. */
  internal fun serializeForTest(response: PortalSearchResponseRecord): String = SkillToolJson.encodeToString(response)

  /** Returns a zero-exit-code [ProgramResult] marker used by CLI tests. */
  internal fun exitCodeMarker(): ProgramResult = ProgramResult(0)
}
