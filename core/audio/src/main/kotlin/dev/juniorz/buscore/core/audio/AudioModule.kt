package dev.juniorz.buscore.core.audio

import dev.juniorz.buscore.core.domain.AudioImporter
import dev.juniorz.buscore.core.domain.RecorderController
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val audioModule =
    module {
        single { RecorderStateHolder() }
        single<RecorderController> { RecorderControllerImpl(androidContext(), get()) }
        single<AudioImporter> { ContentAudioImporter(androidContext(), get(), Dispatchers.IO) }
    }
