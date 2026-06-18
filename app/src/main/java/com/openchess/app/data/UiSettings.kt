package com.openchess.app.data

data class UiSettings(
    // General Settings
    var sounds: Boolean = true,
    var theme: String = "green",
    var premoves: Boolean = false,
    var themeDark: Boolean = false,
    var showBoardCoordinates: Boolean = true, // New setting

    // Analysis Screen Settings
    var showEvalBar: Boolean = true,
    var showThreats: Boolean = false,
    var engineLines: Int = 2,
    var analysisDepth: Int = 15,
    var showBestMoveArrow: Boolean = true
)
