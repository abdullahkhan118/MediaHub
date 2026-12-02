package com.horux.mediahub.di

import com.horux.mediahub.data.repository.inMemoryMediaRepository
import com.horux.mediahub.data.repository.mockMediaRepository
import com.horux.mediahub.domain.repository.MediaRepository
import com.horux.mediahub.domain.usecase.GetLibraryStatsUseCase
import com.horux.mediahub.domain.usecase.GetLibraryUseCase
import com.horux.mediahub.presentation.library.LibraryViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/*
 * How a Koin module runs, in two phases:
 *  1. Building: the `module { … }` body runs ONCE, when this file's vals are initialized.
 *     It only *registers* recipes (definitions). Nothing is created, and nothing can be
 *     looked up yet, because Koin hasn't started.
 *  2. Resolving: after `startKoin`, the first `get<T>()` for a type runs that type's lambda.
 *     That's the only place `get()` belongs, because only then does a container exist.
 */

// `private`: callers start Koin with `sharedModules`; how the list is split is di's business.
private fun dataModule(useMock: Boolean) = module {
    // `single<MediaRepository>`: the type argument is the KEY Koin registers. Without it the
    // key would be the implementation class, and `get<MediaRepository>()` (what the use cases
    // ask for) would fail with NoDefinitionFoundException. Keying by the interface is also the
    // Dependency Inversion Principle: nobody downstream can ask for the implementation.
    //
    // `single` = one instance per Koin container: ONE source of truth, the same guarantee `by lazy` gave AppGraph.
    //
    single<MediaRepository> {
        if (useMock) mockMediaRepository() else inMemoryMediaRepository()
    }
}

private fun useCaseModule(useMock: Boolean) = module {
    // `factoryOf(::X)`: a NEW instance on every lookup. Use cases hold no state, so sharing one
    // buys nothing (AppGraph also built fresh ones per ViewModel).
    // The constructor reference lets Koin call `get()` for each parameter itself, at resolve
    // time (phase 2), so it finds the `single<MediaRepository>` above. It's the same as
    // `factory { GetLibraryUseCase(get()) }`, just shorter, and koin-test's verify() can read it.
    includes(dataModule(useMock))
    factoryOf(::GetLibraryUseCase)
    factory {
        GetLibraryStatsUseCase(get())
    }
}

private fun viewModelModule(useMock: Boolean) = module {
    includes(useCaseModule(useMock))
    viewModel{
        LibraryViewModel(get(), get())
    }
}

/**
 * Everything both apps share. androidApp: `startKoin { modules(sharedModules + androidPlatformModule) }`.
 * The iOS umbrella (Day 8): `startKoin { modules(sharedModules + iosPlatformModule(platform)) }`.
 *
 * A `val`, not a function: modules are built once and reused. A `fun` would build a fresh copy
 * of every definition on each call.
 * A plain list instead of `includes(...)`: the order and contents are obvious at the call site.
 */
fun sharedModules(useMock: Boolean) = module {
    includes(viewModelModule(useMock))
}

fun initKoin(useMock: Boolean) {
    startKoin {
        modules(sharedModules(useMock))
    }
}
