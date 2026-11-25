package dev.juniorz.buscore.feature.library.di

import dev.juniorz.buscore.feature.library.presentation.LibraryViewModel
import dev.juniorz.buscore.feature.library.presentation.SessionListViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val libraryFeatureModule =
    module {
        viewModelOf(::LibraryViewModel)
        viewModel { params -> SessionListViewModel(params.get(), get()) }
    }
