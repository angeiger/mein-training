package de.meintraining.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.meintraining.app.catalog.Alternatives
import de.meintraining.app.catalog.Exercise
import de.meintraining.app.ui.components.BigButton
import de.meintraining.app.ui.components.BigOutlinedButton
import de.meintraining.app.ui.components.ExerciseAnimation
import de.meintraining.app.ui.theme.Paper
import de.meintraining.app.workout.Workout
import de.meintraining.app.workout.proposals

/** "Gerät besetzt": an exercise that trains the same, or doing the next one first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusySheet(
    workout: Workout,
    onSwap: (Exercise) -> Unit,
    onBringForward: () -> Unit,
    onDismiss: () -> Unit,
) {
    val occupied = workout.current ?: return
    val proposals = remember(occupied) {
        workout.proposals { Alternatives.of(it, workout.exercises.values.toList()) }
    }
    var shown by rememberSaveable(occupied.exercise.id) { mutableIntStateOf(0) }
    val proposal = proposals.getOrNull(shown % proposals.size.coerceAtLeast(1))
    val first = workout.toBringForward

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Paper,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "„${occupied.exercise.name}“ ist besetzt?",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (proposal != null) {
                Column {
                    Text("Mach stattdessen:", style = MaterialTheme.typography.titleMedium)
                    Text(proposal.name, style = MaterialTheme.typography.headlineMedium)
                    val same = proposal.primary.filter { it in occupied.planned.exercise.primary }
                    if (same.isNotEmpty()) {
                        Text(
                            "Trainiert auch: " + same.joinToString { it.title },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                ExerciseAnimation(proposal, height = 150.dp)
                BigButton("Diese Übung machen", onClick = { onSwap(proposal) }, icon = Icons.Filled.Check)
                if (proposals.size > 1) {
                    BigOutlinedButton("Anderer Vorschlag", onClick = { shown++ }, icon = Icons.Filled.Refresh)
                }
            } else {
                Text(
                    "Dafür kenne ich heute keinen passenden Ersatz.",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (first != null) {
                BigOutlinedButton("Andere Übung vorziehen", onClick = onBringForward, icon = Icons.Filled.SwapVert)
                Text(
                    "Dann kommt jetzt „${first.exercise.name}“. „${occupied.exercise.name}“ rückt dahinter, damit du sie nicht vergisst.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp),
            ) { Text("Abbrechen", style = MaterialTheme.typography.labelLarge) }
        }
    }
}
