package com.example.livewatchlist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.livewatchlist.presentation.theme.LiveWatchlistTheme
import com.example.livewatchlist.presentation.watchlist.WatchlistRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            LiveWatchlistTheme {
                WatchlistRoute()
            }
        }
    }
}
