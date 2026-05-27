package fr.isen.valentin.wall_e

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.isen.valentin.wall_e.ble.BleConnectionViewModel
import fr.isen.valentin.wall_e.ui.theme.BackgroundDark
import fr.isen.valentin.wall_e.ui.theme.PrimaryYellow
import fr.isen.valentin.wall_e.ui.theme.SurfaceDark
import fr.isen.valentin.wall_e.ui.theme.TextGray
import kotlinx.coroutines.delay

@Composable
fun RouteActiveScreen(
    viewModel: BleConnectionViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var localMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(uiState.isTimerRunning) {
        if (uiState.isTimerRunning) {
            val startTime = System.currentTimeMillis()
            while (true) {
                delay(16)
                localMs = System.currentTimeMillis() - startTime
            }
        }
    }

    val displayTime = when {
        uiState.isTimerRunning -> formatElapsed(localMs)
        uiState.timerMs > 0L -> formatFirmware(uiState.timerMs)
        else -> "00:00.000"
    }

    val subText = if (!uiState.isTimerRunning && uiState.timerMs == 0L) "En attente du départ" else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDark),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.padding(top = 48.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = uiState.routeName,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            if (uiState.routeDifficulty.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = uiState.routeDifficulty,
                    color = PrimaryYellow,
                    fontSize = 18.sp
                )
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .background(SurfaceDark)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = displayTime,
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold
                )
                if (subText != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = subText,
                        color = TextGray,
                        fontSize = 14.sp
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(bottom = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!uiState.isTimerRunning && uiState.timerMs > 0L) {
                Button(
                    onClick = { viewModel.resetTimer() },
                    modifier = Modifier.fillMaxWidth(0.7f),
                    colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark)
                ) {
                    Text(
                        text = "Nouveau départ",
                        color = PrimaryYellow,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Button(
                onClick = {
                    viewModel.disconnect()
                    onBackClick()
                },
                modifier = Modifier.fillMaxWidth(0.7f),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryYellow)
            ) {
                Text(
                    text = "Quitter la voie",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val millis = ms % 1000
    return "%02d:%02d.%03d".format(min, sec, millis)
}

private fun formatFirmware(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    val millis = ms % 1000
    return "%02d:%02d.%03d".format(min, sec, millis)
}
