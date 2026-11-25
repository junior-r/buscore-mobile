package dev.juniorz.buscore.feature.knowledge.di

import dev.juniorz.buscore.feature.knowledge.presentation.AskViewModel
import dev.juniorz.buscore.feature.knowledge.presentation.ConceptDetailViewModel
import dev.juniorz.buscore.feature.knowledge.presentation.ConceptsViewModel
import dev.juniorz.buscore.feature.knowledge.presentation.SearchViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val knowledgeFeatureModule =
    module {
        viewModelOf(::SearchViewModel)
        viewModelOf(::ConceptsViewModel)
        viewModelOf(::AskViewModel)
        viewModel { params -> ConceptDetailViewModel(params.get(), get()) }
    }
