package com.example.infusoryassignment.model

import androidx.compose.ui.geometry.Offset
import java.util.UUID

data class ModelInstance(
    val id: UUID = UUID.randomUUID(),
    val assetPath: String,
    val offset: Offset = Offset(200f, 200f),
    val scale: Float = 1f,
    val isInteractionMode: Boolean = false,
    val showLabels: Boolean = false
)
