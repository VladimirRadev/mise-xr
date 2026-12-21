package com.vladimirradev.mise

import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.vladimirradev.mise.content.HomePage
import com.vladimirradev.mise.content.ORB_TIMER_KEY
import com.vladimirradev.mise.content.ORB_WINDOW_ID
import com.vladimirradev.mise.content.OrbWindow
import com.vladimirradev.mise.core.nextOrbSpot

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                HomePage()
            }
        }
        WindowContainer(
            id = ORB_WINDOW_ID,
            form = Form.Volumetric,
            defaultSize = WindowContainerSize(width = 380.dp, height = 460.dp, depth = 360.dp),
            // Same angular size as the recipe window, so the label stays readable from across the kitchen.
            worldScale = WorldScale.Dynamic,
            enableMaterialBackground = false,
            // Without an anchor the system opens it straight ahead, hidden behind the recipe window.
            placement = {
                val orbs = containers.filter { it.id == ORB_WINDOW_ID }
                val spot = nextOrbSpot(orbs.map { it.tag })
                val anchor = spot.anchorTag?.let { tag -> orbs.firstOrNull { it.tag == tag } } ?: containers.firstOrNull { it.id != ORB_WINDOW_ID }
                anchor?.let { if (spot.right) Placement.right(it) else Placement.left(it) } ?: Placement.none()
            },
        ) {
            PicoTheme {
                OrbWindow(bundle?.getInt(ORB_TIMER_KEY, -1) ?: -1)
            }
        }
    }
