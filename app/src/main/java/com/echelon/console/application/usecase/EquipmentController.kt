package com.echelon.console.application.usecase

import com.echelon.console.domain.InclineTenths
import com.echelon.console.domain.SpeedTenths

interface EquipmentController {
    fun startWorkout()

    fun stopWorkout()

    fun setSpeed(speed: SpeedTenths)

    fun setIncline(incline: InclineTenths)
}
