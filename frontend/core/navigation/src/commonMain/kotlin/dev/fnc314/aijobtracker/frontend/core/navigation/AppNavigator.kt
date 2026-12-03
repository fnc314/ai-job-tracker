package dev.fnc314.aijobtracker.frontend.core.navigation

/**
 * High-level navigation interface for the application.
 *
 * Feature screens inject this interface to perform navigation without knowing
 * the underlying back stack implementation. All navigation methods are
 * side-effect only and return [Unit].
 */
public interface AppNavigator {
    /** Navigate to a job application detail screen. */
    public fun navigateToApplicationDetails(applicationId: ApplicationId)

    /** Navigate to a company detail screen. */
    public fun navigateToCompanyDetails(companyId: CompanyId)

    /** Navigate to a top-level destination (bottom nav targets). */
    public fun navigateTo(topLevelDestination: TopLevelDestination)

    /** Navigate to the settings screen. */
    public fun navigateToSettings()

    /** Navigate to the scrape session history screen. */
    public fun navigateToScrapeHistory()

    /** Navigate to the investigation screen for a scraped posting. */
    public fun navigateToScrapeResult(postingId: ScrapePostingId)

    /**
     * Opens the Apply assistant for a scraped posting.
     *
     * Prefill values are carried in the navigation contract for the Phase 1 Apply-route integration.
     *
     * @param initialUrl Original posting URL.
     * @param initialCompany Employer name.
     * @param initialRole Posting title.
     * @param initialDescription Posting description.
     */
    public fun navigateToApply(
        initialUrl: String = "",
        initialCompany: String = "",
        initialRole: String = "",
        initialDescription: String = "",
    )

    /** Navigate to an arbitrary [JobApplicationsTrackerNavKey] destination. */
    public fun navigate(key: JobApplicationsTrackerNavKey)

    /** Log in — switch root to the main application screen, clearing the back stack. */
    public fun login()

    /** Log out — switch root to the sign-in screen, clearing the back stack. */
    public fun logout()

    /** Pop the top entry from the back stack if more than one entry exists. */
    public fun popBackStack()
}
