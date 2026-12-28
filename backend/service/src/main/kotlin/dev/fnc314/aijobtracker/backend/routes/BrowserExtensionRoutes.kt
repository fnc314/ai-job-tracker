package dev.fnc314.aijobtracker.backend.routes

import dev.fnc314.aijobtracker.backend.BackendRouteErrors
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val extensionRouteJson = Json {
  ignoreUnknownKeys = true
  encodeDefaults = true
}

/**
 * Compact schema for a single form control extracted from an ATS page by the browser extension.
 *
 * @property fieldId Stable DOM identifier or generated selector key for the control.
 * @property name HTML `name` attribute, if present.
 * @property label Human-readable `<label>` or `aria-label` text.
 * @property placeholder Input `placeholder` text, if present.
 * @property autocomplete HTML `autocomplete` hint (e.g. `given-name`, `email`).
 * @property type HTML input type (`text`, `email`, `tel`, `url`, `file`, `textarea`, `select`).
 */
@Serializable
public data class ExtensionFormField(
  public val fieldId: String,
  public val name: String = "",
  public val label: String = "",
  public val placeholder: String = "",
  public val autocomplete: String = "",
  public val type: String = "text",
)

/**
 * Request payload for `POST /api/jobs/quick-ingest` sent by the browser extension.
 *
 * @property url Canonical or raw URL of the active job posting tab.
 * @property pageHtml Optional raw HTML or extracted text from the active tab.
 * @property title Optional role title detected in the DOM.
 * @property company Optional company name detected in the DOM.
 * @property persist Whether to persist the ingested application record to Firestore.
 */
@Serializable
public data class ExtensionQuickIngestRequest(
  public val url: String,
  public val pageHtml: String? = null,
  public val title: String? = null,
  public val company: String? = null,
  public val persist: Boolean = true,
)

/**
 * Candidate identity fields used by [ExtensionAutofillMapper] to populate standard ATS forms.
 *
 * @property firstName Candidate given name.
 * @property lastName Candidate family name.
 * @property fullName Candidate full display name.
 * @property email Candidate contact email address.
 * @property phone Candidate contact phone number.
 * @property location Candidate city/state location.
 * @property linkedInUrl Candidate LinkedIn profile URL.
 * @property githubUrl Candidate GitHub profile URL.
 * @property portfolioUrl Candidate portfolio website URL.
 */
@Serializable
public data class ExtensionCandidateProfile(
  public val firstName: String = "",
  public val lastName: String = "",
  public val fullName: String = "",
  public val email: String = "",
  public val phone: String = "",
  public val location: String = "",
  public val linkedInUrl: String = "",
  public val githubUrl: String = "",
  public val portfolioUrl: String = "",
)

/**
 * Request payload for `POST /api/autofill/map`.
 *
 * @property applicationId Target application identifier bound to the active ATS tab.
 * @property fields Form controls extracted from the ATS DOM / Shadow DOM.
 * @property profile Optional candidate profile overrides for deterministic mapping.
 */
@Serializable
public data class ExtensionAutofillRequest(
  public val applicationId: String = "",
  public val fields: List<ExtensionFormField> = emptyList(),
  public val profile: ExtensionCandidateProfile = ExtensionCandidateProfile(),
)

/**
 * Single mapped field result returned by [ExtensionAutofillMapper].
 *
 * @property fieldId Identifier matching [ExtensionFormField.fieldId].
 * @property value Proposed value to populate into the form control, or empty when unmapped.
 * @property needsReview True when the field is a custom or ambiguous prompt requiring human review.
 * @property source Semantic rule that matched the field (e.g. `semantic:email`, `unmapped`).
 */
@Serializable
public data class ExtensionAutofillEntry(
  public val fieldId: String,
  public val value: String,
  public val needsReview: Boolean = false,
  public val source: String = "unmapped",
)

/**
 * Response payload for `POST /api/autofill/map`.
 *
 * @property applicationId Application identifier echoed from the request.
 * @property entries Ordered list of mapped form entries.
 * @property populatedCount Number of fields populated with a non-empty value.
 * @property reviewCount Number of fields flagged for human review.
 */
@Serializable
public data class ExtensionAutofillResponse(
  public val applicationId: String,
  public val entries: List<ExtensionAutofillEntry>,
  public val populatedCount: Int,
  public val reviewCount: Int,
)

/**
 * Response payload for `GET /api/applications/by-url`.
 *
 * @property found Whether a tracked application matches the normalized URL.
 * @property normalizedUrl Normalized URL resolved via [ApplyPipelineCoordinator.resolveFetchUrl].
 * @property applicationId Matched application ID, if found.
 * @property status Current canonical `TrackerStatus`, if found.
 * @property cvArtifactUrl Download/preview URL for the tailored CV PDF, if drafted.
 * @property coverLetterArtifactUrl Download/preview URL for the tailored cover letter PDF, if drafted.
 */
@Serializable
public data class ExtensionApplicationLookupResponse(
  public val found: Boolean,
  public val normalizedUrl: String,
  public val applicationId: String? = null,
  public val status: String? = null,
  public val cvArtifactUrl: String? = null,
  public val coverLetterArtifactUrl: String? = null,
)

/**
 * Deterministic Layer 1 semantic mapper for standard ATS form controls (Greenhouse, Lever, Ashby, Workable).
 */
public object ExtensionAutofillMapper {
  /**
   * Maps [fields] against [profile] using semantic HTML attributes (`autocomplete`, `name`, `label`, `placeholder`).
   *
   * Any unrecognized or open-ended text/textarea prompt is flagged with `needsReview = true` and never guessed.
   *
   * @param applicationId Target application identifier.
   * @param fields Extracted ATS form fields.
   * @param profile Candidate profile values.
   * @return Structured autofill response with populated and review counts.
   */
  public fun mapFields(
    applicationId: String,
    fields: List<ExtensionFormField>,
    profile: ExtensionCandidateProfile,
  ): ExtensionAutofillResponse {
    val entries = fields.map { field -> mapSingleField(field, profile) }
    return ExtensionAutofillResponse(
      applicationId = applicationId,
      entries = entries,
      populatedCount = entries.count { it.value.isNotBlank() },
      reviewCount = entries.count { it.needsReview },
    )
  }

  private fun mapSingleField(field: ExtensionFormField, profile: ExtensionCandidateProfile): ExtensionAutofillEntry {
    val haystack = listOf(field.autocomplete, field.name, field.label, field.placeholder)
      .joinToString(" ")
      .lowercase()

    val (value, source) = if (field.type.equals("file", ignoreCase = true)) {
      "" to "file:attach-pdf"
    } else {
      val rules = listOf(
        listOf("given-name", "first name", "first_name") to (profile.firstName to "semantic:firstName"),
        listOf("family-name", "last name", "last_name") to (profile.lastName to "semantic:lastName"),
        listOf("full name", "full_name") to (
          profile.fullName.ifBlank { "${profile.firstName} ${profile.lastName}".trim() } to "semantic:fullName"
          ),
        listOf("email") to (profile.email to "semantic:email"),
        listOf("phone") to (profile.phone to "semantic:phone"),
        listOf("linkedin") to (profile.linkedInUrl to "semantic:linkedIn"),
        listOf("github") to (profile.githubUrl to "semantic:github"),
        listOf("portfolio", "website") to (profile.portfolioUrl to "semantic:portfolio"),
        listOf("location", "city") to (profile.location to "semantic:location"),
      )
      when {
        field.autocomplete.equals("name", true) -> {
          profile.fullName.ifBlank { "${profile.firstName} ${profile.lastName}".trim() } to "semantic:fullName"
        }

        field.type.equals("email", true) -> {
          profile.email to "semantic:email"
        }

        field.type.equals("tel", true) -> {
          profile.phone to "semantic:phone"
        }

        else -> {
          rules.firstOrNull { (tokens, _) -> tokens.any(haystack::contains) }?.second
            ?: ("" to "unmapped")
        }
      }
    }

    val needsReview = source == "unmapped"
    return ExtensionAutofillEntry(
      fieldId = field.fieldId,
      value = value,
      needsReview = needsReview,
      source = source,
    )
  }
}

/**
 * Registers browser extension API routes for URL-bound lookup, 1-click capture, and ATS form-fill mapping.
 */
public fun Route.browserExtensionRoutes() {
  get("/api/applications/by-url") {
    BackendRouteErrors.executeRoute(call) {
      val rawUrl = call.request.queryParameters["url"]?.trim().orEmpty()
      if (rawUrl.isBlank()) {
        call.respondText(
          """{"error":"Missing required query parameter: url"}""",
          ContentType.Application.Json,
          HttpStatusCode.BadRequest,
        )
        return@executeRoute
      }
      val normalizedUrl = ApplyPipelineCoordinator.resolveFetchUrl(rawUrl)
      val response = ExtensionApplicationLookupResponse(
        found = false,
        normalizedUrl = normalizedUrl,
      )
      call.respondText(
        extensionRouteJson.encodeToString(response),
        ContentType.Application.Json,
      )
    }
  }

  post("/api/jobs/quick-ingest") {
    BackendRouteErrors.executeRoute(call) {
      val request = extensionRouteJson.decodeFromString<ExtensionQuickIngestRequest>(call.receiveText())
      val result = ApplyPipelineCoordinator.evaluateDeterministic(
        url = request.url,
        rawText = request.pageHtml,
        companyOverride = request.company,
        roleOverride = request.title,
        providedApplicationId = null,
        persistToRemote = request.persist,
      )
      call.respondText(
        extensionRouteJson.encodeToString(result),
        ContentType.Application.Json,
      )
    }
  }

  post("/api/autofill/map") {
    BackendRouteErrors.executeRoute(call) {
      val request = extensionRouteJson.decodeFromString<ExtensionAutofillRequest>(call.receiveText())
      val response = ExtensionAutofillMapper.mapFields(
        applicationId = request.applicationId,
        fields = request.fields,
        profile = request.profile,
      )
      call.respondText(
        extensionRouteJson.encodeToString(response),
        ContentType.Application.Json,
      )
    }
  }
}
