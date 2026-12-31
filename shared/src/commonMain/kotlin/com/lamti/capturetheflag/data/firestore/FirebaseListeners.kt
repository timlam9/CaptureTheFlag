package com.lamti.capturetheflag.data.firestore

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn

/**
 * Opens and closes a Firebase listener on the main thread. On iOS the library keeps its listeners in a
 * list that breaks when two threads change it together, and the app crashes.
 */
internal fun <T> Flow<T>.listenOnMainThread(): Flow<T> = flowOn(Dispatchers.Main)
