package com.vladimirradev.mise

import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.vladimirradev.mise.content.HomePage
import com.vladimirradev.mise.content.TIMER_SHELF_ID
import com.vladimirradev.mise.content.TimerShelf

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                HomePage()
            }
        }
        WindowContainer(
            id = TIMER_SHELF_ID,
            form = Form.Volumetric,
            defaultSize = WindowContainerSize(width = 960.dp, height = 520.dp, depth = 320.dp),
        ) {
            PicoTheme {
                TimerShelf()
            }
        }
    }
