package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SoraApp
import com.example.ui.SoraViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SoraApplication
        setContent {
            val vm: SoraViewModel = viewModel(factory = SoraViewModel.factory(app.container))
            SoraApp(vm)
        }
    }
}
