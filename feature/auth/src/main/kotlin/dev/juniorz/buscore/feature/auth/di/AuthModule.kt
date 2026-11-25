package dev.juniorz.buscore.feature.auth.di

import dev.juniorz.buscore.core.domain.SignInUseCase
import dev.juniorz.buscore.feature.auth.presentation.SignInViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val authFeatureModule =
    module {
        factory { SignInUseCase(get()) }
        viewModelOf(::SignInViewModel)
    }
