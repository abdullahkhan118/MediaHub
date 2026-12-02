// Why does this (almost empty) file exist?
//
// `:shared` is the umbrella module: it has no logic of its own, it only packages
// :shared:domain and :shared:presentation into Shared.framework for iOS.
//
// But Kotlin/Native skips a module that has ZERO source files: its compile task
// reports NO-SOURCE, so no klib is produced, so the link task is NO-SOURCE too,
// and Shared.framework is never created. The Xcode task that copies the framework
// (FrameworkCopy) then fails because there's nothing to copy.
//
// One source file is enough to make the compilation (and so the link) run.
// It lives in iosMain because this module only has iOS targets.
//
// Keep real code out of here: put logic in domain/presentation and `export` them.
package com.horux.mediahub.shared

import com.horux.mediahub.di.initKoin

fun initKoinIos(useMock: Boolean) = initKoin(useMock)
