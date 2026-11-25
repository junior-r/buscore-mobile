package dev.juniorz.buscore.feature.record.di

import dev.juniorz.buscore.core.domain.ImportAudioUseCase
import dev.juniorz.buscore.core.domain.StartRecordingUseCase
import dev.juniorz.buscore.feature.record.presentation.RecordViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val recordFeatureModule =
    module {
        factory { StartRecordingUseCase(get()) }
        factory { ImportAudioUseCase(get()) }
        viewModelOf(::RecordViewModel)
    }
