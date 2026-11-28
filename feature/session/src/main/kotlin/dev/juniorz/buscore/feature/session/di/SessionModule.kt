package dev.juniorz.buscore.feature.session.di

import dev.juniorz.buscore.feature.session.presentation.SessionViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val sessionFeatureModule = module { viewModel { params -> SessionViewModel(params.get(), get(), get(), get(), get()) } }
