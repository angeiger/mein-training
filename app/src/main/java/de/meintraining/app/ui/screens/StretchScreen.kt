package de.meintraining.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.meintraining.app.catalog.Stretches
import de.meintraining.app.ui.NoInsets
import de.meintraining.app.ui.components.BackTopBar
import de.meintraining.app.ui.components.FigureAnimation
import de.meintraining.app.ui.components.SectionCard

/** How to do one stretch: picture, duration, steps and breathing. */
@Composable
fun StretchScreen(stretchId: String, onBack: () -> Unit) {
    val stretch = Stretches.get(stretchId)

    Scaffold(
        topBar = { BackTopBar(stretch?.name ?: "", onBack) },
        contentWindowInsets = NoInsets,
    ) { padding ->
        if (stretch == null) return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FigureAnimation(stretch.motion, stretch.highlight, height = 260.dp)

            SectionCard {
                Fact("Dehnt", stretch.muscles.joinToString { it.title })
                Fact("Position", stretch.position)
                Fact("Dauer", "${stretch.holdSeconds} Sekunden halten")
                Fact("Wie oft", stretch.roundsText)
                Fact("Seiten", if (stretch.perSide) "Erst die eine, dann die andere" else "Beide zugleich")
            }
            SectionCard(title = "So geht's") { Steps(stretch.steps) }
            SectionCard(title = "So atmest du") {
                Text(stretch.breathing, style = MaterialTheme.typography.bodyLarge)
            }
            SectionCard(title = "Hier spürst du es") {
                Text(stretch.feel, style = MaterialTheme.typography.bodyLarge)
            }
            TipCard(stretch.tip)
            SectionCard(title = "Gilt für jede Dehnung") {
                for (rule in Stretches.rules) Text("• $rule", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.36f),
        )
        Text(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(0.64f))
    }
}
