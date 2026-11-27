package dev.juniorz.buscore.feature.library.di

import dev.juniorz.buscore.core.domain.CreateCategoryUseCase
import dev.juniorz.buscore.core.domain.CreateTopicUseCase
import dev.juniorz.buscore.feature.library.presentation.LibraryViewModel
import dev.juniorz.buscore.feature.library.presentation.SessionListViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val libraryFeatureModule =
    module {
        factory { CreateCategoryUseCase(get()) }
        factory { CreateTopicUseCase(get()) }
        viewModelOf(::LibraryViewModel)
        viewModel { params -> SessionListViewModel(params.get(), get()) }
    }
