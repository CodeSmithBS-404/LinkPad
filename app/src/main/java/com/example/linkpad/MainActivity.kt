package com.example.linkpad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.linkpad.ui.main.LinkPadMainScreen
import com.example.linkpad.ui.main.MainViewModel
import com.example.linkpad.ui.theme.LinkPadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as LinkPadApplication).repository

        setContent {
            LinkPadTheme {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.factory(repository)
                )
                LinkPadMainScreen(viewModel = mainViewModel)
            }
        }
    }
}
