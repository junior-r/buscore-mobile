package dev.juniorz.buscore.feature.home.di

import dev.juniorz.buscore.core.domain.CheckBackendHealthUseCase
import dev.juniorz.buscore.core.domain.SignOutUseCase
import dev.juniorz.buscore.feature.home.presentation.HomeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val homeModule =
    module {
        factory { CheckBackendHealthUseCase(get()) }
        factory { SignOutUseCase(get()) }
        viewModelOf(::HomeViewModel)
    }
