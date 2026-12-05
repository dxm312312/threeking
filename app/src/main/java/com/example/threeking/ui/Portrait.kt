package com.example.threeking.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource

@Composable
fun Portrait(officerId: String, name: String, tint: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val resId = remember(officerId) {
        context.resources.getIdentifier("portrait_$officerId", "drawable", context.packageName)
    }
    if (resId != 0) {
        Image(
            painter = painterResource(resId),
            contentDescription = name,
            modifier = modifier.clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(modifier.clip(CircleShape).background(tint), contentAlignment = Alignment.Center) {
            Text(name.take(1), color = Color(0xFFF3E6C8), style = MaterialTheme.typography.titleMedium)
        }
    }
}
