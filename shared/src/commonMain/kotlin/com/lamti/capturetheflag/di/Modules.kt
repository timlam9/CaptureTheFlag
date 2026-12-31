package com.lamti.capturetheflag.di

import com.lamti.capturetheflag.data.authentication.AuthenticationRepository
import com.lamti.capturetheflag.data.battle.BattleServer
import com.lamti.capturetheflag.data.firestore.FirebaseDatabaseRepository
import com.lamti.capturetheflag.data.firestore.FirestoreRepositoryImpl
import com.lamti.capturetheflag.data.firestore.GamesRepository
import com.lamti.capturetheflag.data.firestore.PlayersRepository
import com.lamti.capturetheflag.domain.FirestoreRepository
import com.lamti.capturetheflag.domain.FlagPlacer
import com.lamti.capturetheflag.domain.GameEngine
import com.lamti.capturetheflag.domain.session.GameSession
import com.lamti.capturetheflag.domain.session.GeofenceEvents
import com.lamti.capturetheflag.platform.Toaster
import com.lamti.capturetheflag.platform.ioDispatcher
import com.lamti.capturetheflag.platform.isAppInForeground
import com.lamti.capturetheflag.platform.platformModule
import com.lamti.capturetheflag.presentation.ui.DatastoreHelper
import com.lamti.capturetheflag.presentation.ui.activity.MainViewModel
import com.lamti.capturetheflag.presentation.ui.fragments.ar.ArViewModel
import com.lamti.capturetheflag.presentation.ui.fragments.maps.MapViewModel
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.database.database
import dev.gitlive.firebase.firestore.firestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

private const val DATABASE_URL = "https://corded-racer-341709-default-rtdb.europe-west1.firebasedatabase.app"

private val commonModule = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { Toaster() }
    single { DatastoreHelper(get()) }

    single { Firebase.auth }
    single { Firebase.firestore }
    single { Firebase.database(DATABASE_URL) }
    single { AuthenticationRepository(get(), get(), ioDispatcher) }
    single { PlayersRepository(get(), ioDispatcher) }
    single { GamesRepository(get(), ioDispatcher, get(), get()) }
    single { FirebaseDatabaseRepository(get(), get(), ioDispatcher) }
    single { BattleServer(get(), ioDispatcher) }
    single<FirestoreRepository> { FirestoreRepositoryImpl(get(), get(), get(), get(), get()) }

    single { GeofenceEvents(get(), get(), get(), get(), ::isAppInForeground) }
    single { GameSession(get(), get(), get(), get(), get(), get(), ::isAppInForeground) }
    single { GameEngine(get(), get(), get(), get()) }
    single { FlagPlacer(get(), get()) }

    viewModel { MainViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { MapViewModel(get(), get(), get(), get(), get()) }
    viewModel { ArViewModel(get(), get()) }
}

fun initKoin(declaration: KoinAppDeclaration = {}) = startKoin {
    declaration()
    modules(commonModule, platformModule)
}
