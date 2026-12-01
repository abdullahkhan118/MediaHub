package com.horux.mediahub

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.horux.mediahub.ui.App // the Compose UI lives in :shared:ui, not presentation

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            // `viewModel { … }` (lifecycle-viewmodel-compose) creates the ViewModel ONCE per
            // ViewModelStoreOwner (this Activity) and returns the SAME instance after a rotation.
            // The lambda is the factory: it only runs when no instance exists yet.
            // Calling `AppGraph.libraryViewModel()` directly here would create a NEW ViewModel
            // on every recomposition and lose its state.
            val libraryViewModel = viewModel { AppGraph.libraryViewModel() }
            App(libraryViewModel = libraryViewModel)
        }
    }
}

// The old AppAndroidPreview is gone: App now needs a ViewModel. Previews live next to the
// screen instead, in :shared:ui (LibraryScreenPreviews.kt), and they take plain state.
