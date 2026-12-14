package com.sonicorbit.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.sonicorbit.app.ui.SonicOrbitApp
import com.sonicorbit.app.ui.SonicOrbitTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addTracks(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            SonicOrbitTheme {
                SonicOrbitApp(vm) { picker.launch(arrayOf("audio/*")) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshHardware()
    }

    override fun onStop() {
        super.onStop()
        vm.pauseIfPlaying() // Arka plan servisi yok; ses kaçağı olmasın diye duraklat.
    }
}
