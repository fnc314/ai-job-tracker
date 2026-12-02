package dev.fnc314.aijobtracker.records.parser

import dev.fnc314.aijobtracker.records.ApplicationChannel
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Type-safe identifier hierarchy for all deterministic and AI-backed skill tools.
 *
 * Serializes directly to the canonical kebab-case [slug] string on JSON wire boundaries while
 * keeping compile-time exhaustiveness and domain grouping in Kotlin code.
 */
@Serializable(with = SkillIdSerializer::class)
public sealed interface SkillId {
  /**
   * Canonical skill slug (e.g. `"ashby-search"`, `"job-scraper"`).
   */
  public val slug: String

  /**
   * Skill category domain (`"search"` or `"workflow"`).
   */
  public val domain: String

  /**
   * Leaf Gradle module directory name under `backend/skills/<domain>/`.
   */
  public val gradleModuleName: String

  /**
   * Job-portal search skills backed by deterministic ATS/aggregator adapters.
   *
   * @property slug Canonical skill identifier string.
   * @property channel Canonical [ApplicationChannel] enum associated with the portal.
   * @property gradleModuleName Module folder name under `backend/skills/search/`.
   */
  @Serializable(with = SearchSkillIdSerializer::class)
  public enum class Search(
    public override val slug: String,
    public val channel: ApplicationChannel,
    public override val gradleModuleName: String = slug.removeSuffix("-search"),
  ) : SkillId {
    ASHBY("ashby-search", ApplicationChannel.ASHBY),
    FREEHIRE("freehire-search", ApplicationChannel.FREEHIRE),
    GREENHOUSE("greenhouse-search", ApplicationChannel.GREENHOUSE),
    HN_HIRING("hn-hiring-search", ApplicationChannel.HACKER_NEWS),
    ICIMS("icims-search", ApplicationChannel.ICIMS),
    LEVER("lever-search", ApplicationChannel.LEVER),
    LINKEDIN("linkedin-search", ApplicationChannel.LINKEDIN),
    REMOTEOK("remoteok-search", ApplicationChannel.REMOTEOK),
    SMARTRECRUITERS("smartrecruiters-search", ApplicationChannel.SMARTRECRUITERS),
    TALEO("taleo-search", ApplicationChannel.TALEO),
    WORKABLE("workable-search", ApplicationChannel.WORKABLE),
    WORKDAY("workday-search", ApplicationChannel.WORKDAY),
    ;

    /**
     * Domain identifier for portal search skills.
     */
    public override val domain: String
      get() = "search"

    /**
     * Lookup helpers for [Search] portal skill identifiers.
     */
    public companion object {
      /**
       * Resolves a portal slug or module name (case-insensitive) to a [Search] enum entry.
       *
       * @param raw Raw slug, short module name, or alias (e.g. `"hacker-news"`).
       * @return Matching [Search] entry, or `null` if unknown.
       */
      public fun fromSlugOrNull(raw: String): Search? {
        val normalized = raw.trim().lowercase()
        if (normalized == "hacker-news" || normalized == "hackernews") {
          return HN_HIRING
        }
        return entries.firstOrNull {
          it.slug.equals(normalized, ignoreCase = true) ||
            it.gradleModuleName.equals(normalized, ignoreCase = true)
        }
      }
    }
  }

  /**
   * Orchestration and workflow skills exposed for local CLI and backend offloading.
   *
   * @property slug Canonical skill identifier string.
   * @property gradleModuleName Module folder name under `backend/skills/workflow/`.
   */
  @Serializable(with = WorkflowSkillIdSerializer::class)
  public enum class Workflow(
    public override val slug: String,
    public override val gradleModuleName: String = slug,
  ) : SkillId {
    JOB_SCRAPER("job-scraper"),
    UPSKILL("upskill"),
    APPLICATION_ASSISTANT("job-application-assistant"),
    INTERVIEW_PREP("interview-prep"),
    ;

    /**
     * Domain identifier for workflow skills.
     */
    public override val domain: String
      get() = "workflow"

    /**
     * Lookup helpers for [Workflow] skill identifiers.
     */
    public companion object {
      /**
       * Resolves a workflow slug or module name (case-insensitive) to a [Workflow] entry.
       *
       * @param raw Raw workflow slug or module name.
       * @return Matching [Workflow] entry, or `null` if unknown.
       */
      public fun fromSlugOrNull(raw: String): Workflow? {
        val normalized = raw.trim().lowercase()
        return entries.firstOrNull {
          it.slug.equals(normalized, ignoreCase = true) ||
            it.gradleModuleName.equals(normalized, ignoreCase = true)
        }
      }
    }
  }

  /**
   * Exhaustive registry and parser utilities across all [SkillId] subtypes.
   */
  public companion object {
    /**
     * All defined [SkillId] entries across search and workflow domains.
     */
    public val entries: List<SkillId> = Search.entries + Workflow.entries

    /**
     * Resolves a slug or short module name (case-insensitive) to any known [SkillId].
     *
     * @param raw Raw slug or module identifier.
     * @return Matching [SkillId], or `null` if unrecognized.
     */
    public fun fromSlugOrNull(raw: String): SkillId? =
      Search.fromSlugOrNull(raw) ?: Workflow.fromSlugOrNull(raw)
  }
}

/**
 * JSON serializer encoding any [SkillId] as its canonical [SkillId.slug] string.
 */
public object SkillIdSerializer : KSerializer<SkillId> {
  /**
   * Primitive string descriptor for [SkillId] wire values.
   */
  public override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("SkillId", PrimitiveKind.STRING)

  /**
   * Serializes [value] as [SkillId.slug].
   *
   * @param encoder Target kotlinx.serialization encoder.
   * @param value Skill identifier to encode.
   */
  public override fun serialize(
    encoder: Encoder,
    value: SkillId,
  ): Unit {
    encoder.encodeString(value.slug)
  }

  /**
   * Deserializes a canonical slug string into a typed [SkillId].
   *
   * @param decoder Source kotlinx.serialization decoder.
   * @return Resolved [SkillId] instance.
   * @throws IllegalArgumentException if the decoded slug does not map to a known [SkillId].
   */
  public override fun deserialize(decoder: Decoder): SkillId {
    val raw = decoder.decodeString()
    return requireNotNull(SkillId.fromSlugOrNull(raw)) {
      "Unknown skill id '$raw'"
    }
  }
}

/**
 * JSON serializer encoding [SkillId.Search] directly as its canonical [SkillId.slug] string.
 */
public object SearchSkillIdSerializer : KSerializer<SkillId.Search> {
  /**
   * Primitive string descriptor for [SkillId.Search] wire values.
   */
  public override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("SkillId.Search", PrimitiveKind.STRING)

  /**
   * Serializes [value] as [SkillId.Search.slug].
   *
   * @param encoder Target kotlinx.serialization encoder.
   * @param value Search skill identifier to encode.
   */
  public override fun serialize(
    encoder: Encoder,
    value: SkillId.Search,
  ): Unit {
    encoder.encodeString(value.slug)
  }

  /**
   * Deserializes a canonical slug string into a [SkillId.Search] enum value.
   *
   * @param decoder Source kotlinx.serialization decoder.
   * @return Resolved [SkillId.Search] entry.
   * @throws IllegalArgumentException if the decoded slug does not map to a search skill.
   */
  public override fun deserialize(decoder: Decoder): SkillId.Search {
    val raw = decoder.decodeString()
    return requireNotNull(SkillId.Search.fromSlugOrNull(raw)) {
      "Unknown search skill id '$raw'"
    }
  }
}

/**
 * JSON serializer encoding [SkillId.Workflow] directly as its canonical [SkillId.slug] string.
 */
public object WorkflowSkillIdSerializer : KSerializer<SkillId.Workflow> {
  /**
   * Primitive string descriptor for [SkillId.Workflow] wire values.
   */
  public override val descriptor: SerialDescriptor =
    PrimitiveSerialDescriptor("SkillId.Workflow", PrimitiveKind.STRING)

  /**
   * Serializes [value] as [SkillId.Workflow.slug].
   *
   * @param encoder Target kotlinx.serialization encoder.
   * @param value Workflow skill identifier to encode.
   */
  public override fun serialize(
    encoder: Encoder,
    value: SkillId.Workflow,
  ): Unit {
    encoder.encodeString(value.slug)
  }

  /**
   * Deserializes a canonical slug string into a [SkillId.Workflow] enum value.
   *
   * @param decoder Source kotlinx.serialization decoder.
   * @return Resolved [SkillId.Workflow] entry.
   * @throws IllegalArgumentException if the decoded slug does not map to a workflow skill.
   */
  public override fun deserialize(decoder: Decoder): SkillId.Workflow {
    val raw = decoder.decodeString()
    return requireNotNull(SkillId.Workflow.fromSlugOrNull(raw)) {
      "Unknown workflow skill id '$raw'"
    }
  }
}
