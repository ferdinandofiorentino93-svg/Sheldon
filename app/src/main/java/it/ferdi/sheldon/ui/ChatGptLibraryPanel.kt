package it.ferdi.sheldon.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ChatGptLibraryPanel(
    onOpenLibrary: () -> Unit,
    onOpenImages: () -> Unit,
    onOpenGuide: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Metti ordine anche su ChatGPT",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Questa sezione apre le aree ufficiali del tuo account ChatGPT e ti accompagna nella pulizia. Sheldon non legge la tua Libreria e non cancella contenuti remoti: ogni rimozione viene eseguita da te dentro ChatGPT.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Immagini create con ChatGPT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Apri Immagini per vedere le immagini generate nelle tue chat. Nell'app ChatGPT tieni premuta l'immagine da rimuovere; se compare “Rimuovi dalla libreria”, selezionalo e conferma “Rimuovi”. L'immagine resta nella conversazione originale.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onOpenImages,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apri Immagini in ChatGPT")
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Libreria / ChatGPT Spazio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "Qui trovi file caricati e creati, comprese le immagini salvate separatamente dalle conversazioni. Apri Libreria o ChatGPT Spazio e cerca il contenuto. Sul web puoi usare i filtri per origine (Caricati o Generati) e tipo di file (Immagini); nell'app mobile i controlli possono variare. Esamina le anteprime e usa le opzioni dell'elemento per rimuovere i file che non vuoi conservare.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onOpenLibrary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apri Libreria ChatGPT")
                }
                Text(
                    "Nota: eliminare una chat e rimuovere un file salvato nella Libreria sono operazioni diverse. Una copia salvata separatamente può restare nella Libreria anche dopo aver eliminato la chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Prima di eliminare", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("• Controlla l'anteprima e verifica che sia la copia corretta.\n• Le rimozioni nell'account ChatGPT non dipendono dai file presenti sul telefono.\n• Sheldon non conserva password, cookie o token del tuo account.")
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onOpenGuide,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Apri la guida ufficiale OpenAI")
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                "Limite attuale: non esiste in Sheldon una connessione ufficiale che consenta di importare la lista completa dei contenuti ChatGPT o di cancellarli automaticamente. La gestione resta assistita e sicura.",
                modifier = Modifier.padding(14.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
