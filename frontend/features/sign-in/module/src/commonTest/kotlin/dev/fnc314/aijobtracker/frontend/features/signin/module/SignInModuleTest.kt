package dev.fnc314.aijobtracker.frontend.features.signin.module

import dev.fnc314.aijobtracker.frontend.features.signin.ui.SignInViewModel
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertNotNull

class SignInModuleTest {

  @Test
  fun testSignInUiModule_resolvesSignInViewModelSuccessfully() {
    val app = koinApplication {
      modules(signInModule)
    }

    try {
      val viewModel: SignInViewModel = app.koin.get()
      assertNotNull(viewModel)
    } finally {
      app.close()
    }
  }
}
