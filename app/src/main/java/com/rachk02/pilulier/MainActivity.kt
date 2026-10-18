package com.rachk02.pilulier

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rachk02.pilulier.ui.PilulierApp
import com.rachk02.pilulier.ui.PilulierViewModel
import com.rachk02.pilulier.ui.theme.PilulierTheme

class MainActivity : ComponentActivity() {
    private val vm: PilulierViewModel by viewModels {
        viewModelFactory { initializer { PilulierViewModel((application as PilulierApplication).depot) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PilulierTheme {
                PilulierApp(vm)
            }
        }
    }
}
