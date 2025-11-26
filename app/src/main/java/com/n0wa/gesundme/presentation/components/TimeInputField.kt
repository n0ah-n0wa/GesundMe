package com.n0wa.gesundme.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun TimeInputField(
    timeString: String,
    onTimeChange: (String) -> Unit,
    errorMessage: String?,
    modifier: Modifier = Modifier
) {
    // Track TextFieldValue internally to preserve cursor position
    var textFieldValue by remember(timeString) {
        mutableStateOf(TextFieldValue(timeString, TextRange(timeString.length)))
    }
    
    // Update textFieldValue when timeString changes externally (e.g., from ViewModel)
    if (textFieldValue.text != timeString) {
        textFieldValue = TextFieldValue(timeString, TextRange(timeString.length))
    }
    
    Column(modifier = modifier) {
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = { newValue ->
                val oldText = textFieldValue.text
                val oldCursorPosition = textFieldValue.selection.start
                val newCursorPosition = newValue.selection.start
                
                // Only allow numbers
                val digitsOnly = newValue.text.filter { it.isDigit() }
                
                // Auto-format: add colon after 2 digits
                val formatted = when {
                    digitsOnly.isEmpty() -> ""
                    digitsOnly.length <= 2 -> digitsOnly
                    else -> "${digitsOnly.substring(0, 2)}:${digitsOnly.substring(2, minOf(4, digitsOnly.length))}"
                }
                
                // Limit to 5 characters (HH:mm)
                if (formatted.length <= 5) {
                    // Calculate new cursor position based on digit count
                    val newFormattedCursorPosition = calculateCursorPosition(
                        oldText = oldText,
                        oldCursorPosition = oldCursorPosition,
                        newInputText = newValue.text,
                        newInputCursorPosition = newCursorPosition,
                        formattedText = formatted
                    )
                    
                    textFieldValue = TextFieldValue(
                        text = formatted,
                        selection = TextRange(newFormattedCursorPosition)
                    )
                    
                    onTimeChange(formatted)
                }
            },
            label = { Text("Time (HH:mm)") },
            placeholder = { Text("00:00") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = errorMessage != null,
            supportingText = errorMessage?.let {
                {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }
}

/**
 * Calculates the new cursor position after formatting the time string.
 * This preserves the cursor position when the user is typing, especially
 * when entering minutes after the colon.
 * 
 * The key insight is to count how many digits were before the cursor in the
 * user's input, then find that same position in the formatted text.
 */
private fun calculateCursorPosition(
    oldText: String,
    oldCursorPosition: Int,
    newInputText: String,
    newInputCursorPosition: Int,
    formattedText: String
): Int {
    // Count how many digits are before the cursor in the user's new input
    val digitsBeforeCursorInInput = newInputText
        .substring(0, newInputCursorPosition.coerceIn(0, newInputText.length))
        .filter { it.isDigit() }
        .length
    
    // Now find the position in the formatted text that corresponds to
    // having that many digits before it
    var digitCount = 0
    for (i in formattedText.indices) {
        if (formattedText[i].isDigit()) {
            digitCount++
            // If we've reached the digit count, place cursor after this digit
            if (digitCount > digitsBeforeCursorInInput) {
                return (i + 1).coerceAtMost(formattedText.length)
            }
        }
    }
    
    // If we haven't found a position (e.g., cursor was at the end),
    // place cursor at the end of the formatted text
    return formattedText.length
}

