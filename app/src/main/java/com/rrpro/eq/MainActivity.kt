package com.rrpro.eq

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rrpro.eq.service.AudioForegroundService
import com.rrpro.eq.ui.RackRoot
import com.rrpro.eq.ui.RackViewModel
import com.rrpro.eq.ui.theme.LocalRackColors
import com.rrpro.eq.ui.theme.RackTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as RrProEqApp).container

        startDspService()
        lifecycleScope.launch { container.engine.start(sessionId = 0) }

        setContent {
            RackTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = LocalRackColors.current.background) {
                    val vm: RackViewModel = viewModel(factory = container.viewModelFactory)
                    val state by vm.ui.collectAsStateWithLifecycle()

                    val recordPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { granted -> if (granted) vm.startListenAnalysis() }

                    RackRoot(
                        state = state,
                        viewModel = vm,
                        hasRecordPermission = ContextCompat.checkSelfPermission(
                            this, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED,
                        onRequestRecordPermission = { recordPermission.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                }
            }
        }
    }

    private fun startDspService() {
        val intent = Intent(this, AudioForegroundService::class.java)
            .setAction(AudioForegroundService.ACTION_START)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    override fun onDestroy() {
        if (isFinishing) {
        // Engine lifecycle dikelola VM; service berhenti manual via aksi STOP bila diperlukan.
        }
        super.onDestroy()
    }
}
