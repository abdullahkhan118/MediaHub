package com.horux.mediahub.ui

import androidx.compose.ui.window.ComposeUIViewController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.horux.mediahub.ui.App
import com.horux.mediahub.ui.navigation.AppNavigator
import platform.UIKit.UIViewController

fun MainViewController(): UIViewController = ComposeUIViewController {
//    val navigator = viewModel {
//        AppNavigator()
//    }
//    App(navigator)
    App(AppNavigator())
}