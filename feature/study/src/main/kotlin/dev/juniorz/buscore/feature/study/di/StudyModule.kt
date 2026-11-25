package dev.juniorz.buscore.feature.study.di

import dev.juniorz.buscore.feature.study.presentation.StudyViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val studyFeatureModule =
    module {
        viewModel { StudyViewModel(get()) }
    }
