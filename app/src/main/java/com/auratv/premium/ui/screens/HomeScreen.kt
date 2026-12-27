package com.auratv.premium.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.*

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun HomeScreen(
    onChannelSelected: (String) -> Unit,
    onMovieSelected: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0F12))
            .padding(32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text(
                text = "Aura TV Premium Pro",
                style = MaterialTheme.typography.displayMedium,
                color = Color.White
            )

            Text(
                text = "Canales en Vivo, Películas y Series de Argentina",
                style = MaterialTheme.typography.titleMedium,
                color = Color.Gray
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { onChannelSelected("telefe") }
                ) {
                    Text(text = "Ver Telefe HD")
                }

                Button(
                    onClick = { onChannelSelected("tn") }
                ) {
                    Text(text = "Ver TN Noticias")
                }

                Button(
                    onClick = { onChannelSelected("tycsports") }
                ) {
                    Text(text = "Ver TyC Sports")
                }
            }
        }
    }
}
