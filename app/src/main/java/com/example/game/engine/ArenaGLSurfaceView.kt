package com.example.game.engine

import android.content.Context
import android.opengl.GLSurfaceView
import com.example.game.model.HudSnapshot

class ArenaGLSurfaceView(
    context: Context,
    sim: GameSimulation,
    onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView(context) {
    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setRenderer(ArenaGLRenderer(sim, onHudSnapshot))
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
