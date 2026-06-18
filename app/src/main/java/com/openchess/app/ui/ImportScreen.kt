package com.openchess.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.openchess.vm.BoardContext
import com.openchess.vm.MainViewModel

@Composable
fun ImportScreenUI(
    vm: MainViewModel,
    onImportComplete: () -> Unit // Callback to navigate after import
) {
    var inputText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Import PGN or FEN", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("Paste PGN or FEN here") },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = {
                    vm.loadFen(inputText.trim(), BoardContext.ANALYZE)
                    onImportComplete() // Navigate to analysis screen
                },
                enabled = inputText.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text("Load FEN to Analyze") }
            Button(
                onClick = {
                    vm.loadPgn(inputText.trim(), BoardContext.ANALYZE)
                    onImportComplete() // Navigate to analysis screen
                },
                enabled = inputText.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) { Text("Load PGN to Analyze") }
        }
    }
}

