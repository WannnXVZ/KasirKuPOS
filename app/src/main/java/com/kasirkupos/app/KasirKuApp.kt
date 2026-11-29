package com.kasirkupos.app

import android.app.Application
import com.kasirkupos.app.core.storage.LocalImageStorage
import com.kasirkupos.app.data.local.PosDatabaseProvider
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class KasirKuApp : Application() {
    @Inject
    lateinit var localImageStorage: LocalImageStorage

    @Inject
    lateinit var databaseProvider: PosDatabaseProvider

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            localImageStorage.ensureSeedImagesCopied()
            val dao = databaseProvider.get().productDao()
            LocalImageStorage.SEED_MENU_IMAGES.forEach { (productName, relativePath) ->
                dao.assignSeedImageIfMissing(productName, relativePath)
            }
        }
    }
}
