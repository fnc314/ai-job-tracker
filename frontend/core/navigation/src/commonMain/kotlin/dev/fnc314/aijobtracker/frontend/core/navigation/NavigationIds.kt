package dev.fnc314.aijobtracker.frontend.core.navigation

import kotlin.jvm.JvmInline

/**
 * Type-safe wrapper for a job application identifier used in navigation routes.
 *
 * @property value Underlying string ID (typically a Firestore document ID).
 */
@JvmInline
public value class ApplicationId(public val value: String)

/**
 * Type-safe wrapper for a company identifier used in navigation routes.
 *
 * @property value Underlying string ID (typically a company slug).
 */
@JvmInline
public value class CompanyId(public val value: String)

/**
 * Type-safe wrapper for a scraped job posting identifier used in navigation routes.
 *
 * @property value Stable identifier assigned to the scraped posting.
 */
@JvmInline
public value class ScrapePostingId(public val value: String)
