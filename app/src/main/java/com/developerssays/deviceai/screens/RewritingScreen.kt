package com.developerssays.deviceai.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.developerssays.deviceai.RewritingViewModel
import com.developerssays.deviceai.RewritingResult
import com.google.mlkit.genai.rewriting.RewriterOptions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewritingScreen(
    onNavigateBack: () -> Unit,
    viewModel: RewritingViewModel = viewModel()
) {
    var inputText by remember { mutableStateOf("") }
    val results by viewModel.results.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectedOutputType by viewModel.selectedOutputType.collectAsState()

    val outputTypes = listOf(
        RewriterOptions.OutputType.ELABORATE to "Elaborate",
        RewriterOptions.OutputType.SHORTEN to "Shorten",
        RewriterOptions.OutputType.REPHRASE to "Rephrase",
        RewriterOptions.OutputType.PROFESSIONAL to "Professional",
        RewriterOptions.OutputType.FRIENDLY to "Friendly",
        RewriterOptions.OutputType.EMOJIFY to "Emojify"
    )
    val outerScrollState = rememberScrollState()
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                // If the outer scroll can scroll in the available direction, let it consume the scroll
                val delta = available.y
                return if (delta < 0 && outerScrollState.canScrollForward ||
                    delta > 0 && outerScrollState.canScrollBackward
                ) {
                    val consumed = outerScrollState.dispatchRawDelta(-delta)
                    Offset(0f, -consumed)
                } else {
                    Offset.Zero
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .nestedScroll(nestedScrollConnection)
            .verticalScroll(outerScrollState)
    ) {
        // Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = "AI Rewriter",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isLoading) "Rewriting..." else "Ready",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isLoading) Color(0xFFFF9800) else Color(0xFF4CAF50)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Input Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Enter text to rewrite:",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Type or paste your text here...") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Output Type Selection
                Text(
                    text = "Choose rewriting style:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(outputTypes) { (type, label) ->
                        FilterChip(
                            onClick = { viewModel.setOutputType(type) },
                            label = { Text(label) },
                            selected = selectedOutputType == type,
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (inputText.isNotBlank()) {
                            viewModel.rewriteText(inputText, selectedOutputType)
                        }
                    },
                    enabled = !isLoading && inputText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rewriting...")
                    } else {
                        Icon(Icons.Default.AddCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rewrite Text")
                    }
                }
            }
        }

        // Results Section
        if (error != null) {
            Spacer(modifier = Modifier.height(16.dp))
            ErrorCard(error = error.orEmpty())
        } else if (results.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            ResultsSection(results = results)
        }
    }
}

@Composable
fun ErrorCard(error: String?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = error.orEmpty(),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
fun ResultsSection(results: List<RewritingResult>) {
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Rewriting Results:",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(8.dp))
                Badge {
                    Text("${results.size}")
                }
            }
        }

        items(results.take(5)) { result ->
            RewritingResultCard(result = result)
        }
    }
}

@Composable
fun RewritingResultCard(result: RewritingResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header with style and confidence
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StyleChip(outputType = result.outputType.toInt())
//                ConfidenceChip(confidence = result.confidence)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Original text
            Text(
                text = "Original:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = result.originalText,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Rewritten text
            Text(
                text = "Rewritten:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = result.rewrittenText,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = {
                        // TODO: Copy to clipboard
                    }
                ) {
                    Icon(Icons.Default.AccountBox, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy")
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        // TODO: Use this text (replace original)
                    }
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Use This")
                }
            }
        }
    }
}

@Composable
fun StyleChip(outputType: Int) {
    val (label, color) = when (outputType) {
        RewriterOptions.OutputType.ELABORATE -> "Elaborate" to Color(0xFF2196F3)
        RewriterOptions.OutputType.SHORTEN -> "Shorten" to Color(0xFF4CAF50)
        RewriterOptions.OutputType.REPHRASE -> "Rephrase" to Color(0xFF9C27B0)
        RewriterOptions.OutputType.PROFESSIONAL -> "Professional" to Color(0xFF607D8B)
        RewriterOptions.OutputType.FRIENDLY -> "Friendly" to Color(0xFFFF9800)
        RewriterOptions.OutputType.EMOJIFY -> "Emojify" to Color(0xFFE91E63)
        else -> "Unknown" to Color.Gray
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.1f),
        modifier = Modifier.padding(4.dp)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.Medium
        )
    }
}


