package dev.fnc314.aijobtracker.backend.skills.runtime

/**
 * Standardized single-abstract-method contract for deterministic and AI-backed skill execution.
 *
 * Implementations can be invoked identically inside local CLI fat JARs and in-process `@backend`
 * HTTP routes.
 *
 * @param Req Typed request input model.
 * @param Res Typed response output model.
 */
public fun interface SkillExecutor<in Req, out Res> {
  /**
   * Executes the skill operation asynchronously for [request].
   *
   * @param request Strongly typed skill input payload.
   * @return Strongly typed skill result payload.
   */
  public suspend operator fun invoke(request: Req): Res
}
