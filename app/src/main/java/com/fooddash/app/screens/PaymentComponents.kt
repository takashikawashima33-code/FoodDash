package com.fooddash.app.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fooddash.app.ui.theme.*

@Composable
fun OrderSummaryCard(totalAmount: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cream20),
        border = BorderStroke(1.dp, CreamBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Order Total",
                color = Brown50,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = totalAmount,
                color = Orange60,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun OtpDigitInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    isFocused: Boolean
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 1 && it.all { char -> char.isDigit() }) onValueChange(it) },
        singleLine = true,
        textStyle = LocalTextStyle.current.copy(
            color = Brown90,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        ),
        shape = RoundedCornerShape(8.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Cream20,
            unfocusedContainerColor = Cream20,
            focusedBorderColor = Orange60,
            unfocusedBorderColor = CreamBorder
        ),
        modifier = Modifier.size(50.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}