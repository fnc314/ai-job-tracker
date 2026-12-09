package dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase

import dev.fnc314.aijobtracker.frontend.core.data.factory.Factory
import dev.fnc314.aijobtracker.frontend.core.data.model.JobApplication
import dev.fnc314.aijobtracker.frontend.core.data.model.OperationResult
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.repository.JobApplicationsListRepository
import dev.fnc314.aijobtracker.frontend.features.jobapplicationslist.domain.usecase.impl.LoadAllJobApplicationsUseCaseImpl
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class JobApplicationsListUseCasesTest {

  private class FakeJobApplicationsListRepository(private val apps: List<JobApplication>) :
    JobApplicationsListRepository {
    var lastForceRefresh: Boolean? = null
    override suspend operator fun invoke(forceRefresh: Boolean): OperationResult<List<JobApplication>> {
      lastForceRefresh = forceRefresh
      return OperationResult.Success(apps)
    }
  }

  @Test
  fun testLoadAllJobApplicationsUseCase_ReturnsRepositoryApps() = runTest {
    val testApps = listOf(Factory.createJobApplication(id = "app-repo", company = "Meta"))
    val repo = FakeJobApplicationsListRepository(testApps)
    val useCase = LoadAllJobApplicationsUseCaseImpl(repo)

    val result = useCase(LoadAllJobApplicationsUseCase.Params())
    assertIs<OperationResult.Success<List<JobApplication>>>(result)
    assertEquals(1, result.value.size)
    assertEquals("app-repo", result.value.first().id)
    assertEquals("Meta", result.value.first().company)
    assertEquals(false, repo.lastForceRefresh)
  }

  @Test
  fun testLoadAllJobApplicationsUseCase_ForwardsForceRefreshParam() = runTest {
    val testApps = listOf(Factory.createJobApplication(id = "app-repo", company = "Meta"))
    val repo = FakeJobApplicationsListRepository(testApps)
    val useCase = LoadAllJobApplicationsUseCaseImpl(repo)

    val result = useCase(LoadAllJobApplicationsUseCase.Params(forceRefresh = true))
    assertIs<OperationResult.Success<List<JobApplication>>>(result)
    assertEquals(1, result.value.size)
    assertEquals(true, repo.lastForceRefresh)
  }
}
