package com.rrpro.eq

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rrpro.eq.audio.AudioEngine
import com.rrpro.eq.audio.ListenAiAnalyzer
import com.rrpro.eq.data.PresetRepository
import com.rrpro.eq.ui.RackViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class RrProEqApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Dependency container manual (tanpa DI framework) — menggantikan Hilt untuk tahap awal. */
class AppContainer(context: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val engine = AudioEngine(context)
    val analyzer = ListenAiAnalyzer(context)
    val repo = PresetRepository(context, scope)

    val viewModelFactory = viewModelFactory {
        initializer {
            val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as Application
            RackViewModel(app, engine, repo, analyzer)
        }
    }
}
