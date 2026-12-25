package de.meintraining.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.meintraining.app.ui.screens.WorkoutTimer
import de.meintraining.app.ui.screens.formatTime
import de.meintraining.app.ui.screens.rememberRemaining
import de.meintraining.app.ui.theme.Teal
import de.meintraining.app.workout.Workout

/** The minimised workout: always in sight, one tap to return to it. */
@Composable
fun WorkoutBar(workout: Workout, timer: WorkoutTimer?, onOpen: () -> Unit, /** Keep clear of the system navigation bar. */ inset: Boolean) {
    val label: String
    val endsAt: Long?
    when (timer) {
        is WorkoutTimer.Rest -> { label = "Pause"; endsAt = timer.endsAt }
        is WorkoutTimer.Hold -> { label = "Halten"; endsAt = timer.endsAt }
        is WorkoutTimer.Cardio -> { label = "Noch"; endsAt = timer.endsAt.takeIf { timer.running } }
        null -> { label = ""; endsAt = null }
    }
    val remaining = rememberRemaining(endsAt)
    Surface(color = Teal, contentColor = Color.White, modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clickable(onClickLabel = "Training fortsetzen", role = Role.Button, onClick = onOpen)
                .then(if (inset) Modifier.navigationBarsPadding() else Modifier)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (remaining != null) "$label ${formatTime(remaining)}"
                    else "Training läuft · Übung ${workout.index + 1} von ${workout.items.size}",
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(
                    workout.current?.exercise?.name.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text("Öffnen", style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Filled.ExpandLess, contentDescription = null, modifier = Modifier.size(32.dp))
        }
    }
}
