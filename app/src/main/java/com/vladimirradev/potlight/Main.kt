package com.vladimirradev.potlight

import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.vladimirradev.potlight.content.HomePage
import com.vladimirradev.potlight.content.ROOM_STAGE_ID
import com.vladimirradev.potlight.content.RoomStage

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                HomePage()
            }
        }
        // Opened with StageStyle.Mixed: the cook sees the real kitchen, and the timers stand in it.
        Stage(id = ROOM_STAGE_ID) {
            PicoTheme {
                RoomStage()
            }
        }
    }
