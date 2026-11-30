package com.smallmedia.yoti

import android.app.Application
import android.content.Context
import com.smallmedia.yoti.data.db.YotiDatabase
import com.smallmedia.yoti.data.index.SafIndexer
import com.smallmedia.yoti.data.settings.SettingsRepository
import com.smallmedia.yoti.nfc.CardEvents
import com.smallmedia.yoti.playback.FeedbackSounds
import com.smallmedia.yoti.playback.PlaybackCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class YotiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Hand-wired singletons; small enough that a DI framework isn't worth it. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val database = YotiDatabase.create(context)
    val settings = SettingsRepository(context)
    val indexer = SafIndexer(context, database.folderDao())
    val cardEvents = CardEvents()
    val sounds = FeedbackSounds(context)
    val playback = PlaybackCoordinator(context, database.progressDao(), appScope)
}
