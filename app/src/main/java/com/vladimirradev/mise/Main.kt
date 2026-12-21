package com.vladimirradev.mise

import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.vladimirradev.mise.content.HomePage
import com.vladimirradev.mise.content.ORB_TIMER_KEY
import com.vladimirradev.mise.content.ORB_WINDOW_ID
import com.vladimirradev.mise.content.OrbWindow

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
        ) {
            PicoTheme {
                OrbWindow(bundle?.getInt(ORB_TIMER_KEY, -1) ?: -1)
            }
        }
    }
