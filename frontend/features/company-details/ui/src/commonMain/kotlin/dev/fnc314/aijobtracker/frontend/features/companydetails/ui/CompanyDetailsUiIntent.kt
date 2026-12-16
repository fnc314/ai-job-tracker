package dev.fnc314.aijobtracker.frontend.features.companydetails.ui

/** User intents handled by the company details screen. */
internal sealed interface CompanyDetailsUiIntent {
  /** Triggers a forced refresh of the current company details. */
  data object Refresh : CompanyDetailsUiIntent

  /** Selects an application from the company's application list. */
  data class SelectApplication(
    /** Identifier of the selected job application. */
    internal val applicationId: String,
  ) : CompanyDetailsUiIntent
}
