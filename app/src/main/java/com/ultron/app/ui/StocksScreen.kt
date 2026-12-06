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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultron.app.model.StockQuoteResponse
import java.util.Locale

@Composable
fun StocksScreen(
    query: String,
    loading: Boolean,
    error: String?,
    data: StockQuoteResponse?,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Stocks & Market News",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Information only — not financial advice. No trading actions.",
                color = UltronColors.WarningAmber,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Ticker or company (e.g. NVDA, RELIANCE.NS)", color = UltronColors.TextMuted) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = UltronColors.RedHighlight,
                        unfocusedBorderColor = UltronColors.CardBorder
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(query) })
                )
                Button(
                    onClick = { onSearch(query) },
                    enabled = !loading && query.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = UltronColors.RedCore)
                ) {
                    Text("Explain")
                }
            }
        }

        if (loading) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = UltronColors.RedHighlight)
                }
            }
        }

        if (!error.isNullOrBlank()) {
            item {
                SectionCard {
                    Text(text = error, color = UltronColors.ErrorRed, fontSize = 14.sp)
                }
            }
        }

        if (data != null) {
            item {
                SectionCard {
                    Text(
                        text = "${data.name} (${data.symbol})",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val priceText = data.price?.let { String.format(Locale.US, "%.2f %s", it, data.currency) } ?: "N/A"
                    val pct = data.changePercent
                    val pctText = pct?.let { String.format(Locale.US, "%+.2f%%", it) } ?: ""
                    val pctColor = when {
                        pct == null -> UltronColors.TextMuted
                        pct >= 0.0 -> UltronColors.SuccessGreen
                        else -> UltronColors.ErrorRed
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(text = priceText, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        if (pctText.isNotBlank()) {
                            Text(text = pctText, color = pctColor, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(text = data.explanation, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
                    if (!data.explanationWarning.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = data.explanationWarning,
                            color = UltronColors.WarningAmber,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = data.disclaimer,
                        color = UltronColors.WarningAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (data.news.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent News",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                items(data.news) { item ->
                    SectionCard {
                        Text(text = item.title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        if (item.publisher.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = item.publisher, color = UltronColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
