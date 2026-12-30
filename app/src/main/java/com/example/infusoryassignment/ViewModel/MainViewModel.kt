package com.example.infusoryassignment.viewmodel

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModel
import com.example.infusoryassignment.model.ModelInstance
import java.util.UUID

class MainViewModel : ViewModel() {
    val activeModels = mutableStateListOf<ModelInstance>()

    // Requirement 1.2: Add a model (max 5)
    fun addModel(fileName: String) {
        if (activeModels.size < 5) {
            val count = activeModels.size
            activeModels.add(
                ModelInstance(
                    assetPath = "models/Test_Models/$fileName",
                    // Stagger new containers so they don't hide each other
                    offset = Offset(100f + count * 60f, 200f + count * 150f)
                )
            )
        }
    }

    fun removeModel(id: UUID) {
        activeModels.removeAll { it.id == id }
    }

    fun updateTransform(id: UUID, pan: Offset, zoom: Float) {
        val index = activeModels.indexOfFirst { it.id == id }
        if (index != -1) {
            val current = activeModels[index]
            activeModels[index] = current.copy(
                offset = current.offset + pan,
                scale = (current.scale * zoom).coerceIn(0.5f, 3.0f)
            )
        }
    }

    fun toggleInteraction(id: UUID) {
        val index = activeModels.indexOfFirst { it.id == id }
        if (index != -1) {
            activeModels[index] = activeModels[index].copy(
                isInteractionMode = !activeModels[index].isInteractionMode
            )
        }
    }

    fun toggleLabels(id: UUID) {
        val index = activeModels.indexOfFirst { it.id == id }
        if (index != -1) {
            activeModels[index] = activeModels[index].copy(
                showLabels = !activeModels[index].showLabels
            )
        }
    }
}