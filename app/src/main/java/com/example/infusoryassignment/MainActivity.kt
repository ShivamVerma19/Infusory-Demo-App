package com.example.infusoryassignment

import android.os.Bundle
import android.view.SurfaceView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.infusoryassignment.ui.ModelContainer
import com.example.infusoryassignment.ui.ModelStage
import com.example.infusoryassignment.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var surface: SurfaceView
    private lateinit var stage: ModelStage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        surface = SurfaceView(this)
        stage = ModelStage(this, surface)
        val files = List(5) { "model${it + 1}.glb" }

        setContent {
            MaterialTheme {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    // One 3D surface behind all containers
                    AndroidView(factory = { surface }, modifier = Modifier.fillMaxSize())

                    viewModel.activeModels.forEach { model ->
                        key(model.id) {
                            ModelContainer(
                                model = model,
                                stage = stage,
                                screenWidth = constraints.maxWidth,
                                screenHeight = constraints.maxHeight,
                                onTransform = { pan, zoom ->
                                    viewModel.updateTransform(model.id, pan, zoom)
                                },
                                onToggleInteraction = { viewModel.toggleInteraction(model.id) },
                                onToggleLabels = { viewModel.toggleLabels(model.id) },
                                onClose = { viewModel.removeModel(model.id) }
                            )
                        }
                    }

                    var showMenu by remember { mutableStateOf(false) }
                    Box(Modifier.align(Alignment.BottomCenter).padding(24.dp)) {
                        Button(onClick = { showMenu = true }) {
                            Text("Add Model (${viewModel.activeModels.size}/5)")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            files.forEach { file ->
                                DropdownMenuItem(
                                    text = { Text(file) },
                                    onClick = {
                                        viewModel.addModel(file)
                                        showMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        stage.start()
    }

    override fun onPause() {
        stage.stop()
        super.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        stage.destroy()
    }
}
