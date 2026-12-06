package com.ultron.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.app.model.MemoryFact

@Composable
fun MemoryScreen(
    memories: List<MemoryFact>,
    onAddMemory: (String) -> Unit,
    onUpdateMemory: (Long, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    var newFact by remember { mutableStateOf("") }
    var editingFact by remember { mutableStateOf<MemoryFact?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var confirmClearAll by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Persistent Memory",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                if (memories.isNotEmpty()) {
                    OutlinedButton(onClick = { confirmClearAll = true }) {
                        Text("Clear All", color = UltronColors.ErrorRed)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Ultron remembers lasting facts about you in SQLite. Say \"Forget that\" or \"Forget <topic>\" anytime by voice.",
                color = UltronColors.TextMuted,
                fontSize = 13.sp
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newFact,
                    onValueChange = { newFact = it },
                    placeholder = { Text("Add a fact (e.g. My channel is about AI tools)", color = UltronColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    )
                )
                Button(
                    onClick = {
                        if (newFact.isNotBlank()) {
                            onAddMemory(newFact)
                            newFact = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Add")
                }
            }
        }

        if (memories.isEmpty()) {
            item {
                SectionCard {
                    Text(
                        text = "No memories saved yet. Tell Ultron something about yourself or add a fact above.",
                        color = UltronColors.TextMuted,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            items(memories, key = { it.id }) { item ->
                SectionCard {
                    Text(text = item.fact, color = Color.White, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            editingFact = item
                            editDraft = item.fact
                        }) {
                            Text("Edit", color = UltronColors.RedHighlight)
                        }
                        TextButton(onClick = { onDeleteMemory(item.id) }) {
                            Text("Delete", color = UltronColors.ErrorRed)
                        }
                    }
                }
            }
        }
    }

    editingFact?.let { target ->
        AlertDialog(
            onDismissRequest = { editingFact = null },
            title = { Text("Edit Memory") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (editDraft.isNotBlank()) {
                            onUpdateMemory(target.id, editDraft)
                        }
                        editingFact = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingFact = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear all memories?") },
            text = { Text("This deletes all saved personal facts from Ultron's local database.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAll()
                        confirmClearAll = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
