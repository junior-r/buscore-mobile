package dev.juniorz.buscore.feature.update.di

import dev.juniorz.buscore.core.domain.InstallUpdateUseCase
import dev.juniorz.buscore.feature.update.presentation.UpdateViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val updateFeatureModule =
    module {
        factory { InstallUpdateUseCase(get(), get()) }
        viewModelOf(::UpdateViewModel)
    }
