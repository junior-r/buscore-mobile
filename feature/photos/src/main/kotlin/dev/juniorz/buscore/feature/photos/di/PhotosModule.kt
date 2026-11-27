package dev.juniorz.buscore.feature.photos.di

import dev.juniorz.buscore.feature.photos.presentation.PhotoDetailViewModel
import dev.juniorz.buscore.feature.photos.presentation.PhotosViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val photosFeatureModule =
    module {
        viewModel { PhotosViewModel(get(), get(), get()) }
        viewModel { params -> PhotoDetailViewModel(params.get(), get(), get(), get()) }
    }
