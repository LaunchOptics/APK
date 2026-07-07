package com.launchoptics.osvirtualizer.engine

sealed interface VmRuntimeState {
    data object Stopped : VmRuntimeState
    data object Starting : VmRuntimeState
    data class Running(val accel: AccelResult, val sockets: VmSockets) : VmRuntimeState
    data object Stopping : VmRuntimeState
    data class Error(val message: String) : VmRuntimeState
}
