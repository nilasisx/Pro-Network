package com.theastramind.pronetwork.service

import com.theastramind.pronetwork.domain.model.VpnState
import com.theastramind.pronetwork.domain.model.VpnStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

object VpnStateHolder {
    private val _state = MutableStateFlow(VpnState())
    val state: StateFlow<VpnState> = _state.asStateFlow()

    val isServiceRunning = AtomicBoolean(false)

    fun update(newState: VpnState) {
        _state.value = newState
    }

    fun updateBlockedPackets(count: Long) {
        _state.update { current ->
            if (current.isActive && isServiceRunning.get()) {
                current.copy(blockedPackets = count)
            } else {
                current
            }
        }
    }

    fun clearError() {
        _state.update { current ->
            if (current.errorMessage != null || current.status == VpnStatus.ERROR) {
                current.copy(
                    status = if (isServiceRunning.get()) VpnStatus.ACTIVE else VpnStatus.OFF,
                    errorMessage = null
                )
            } else {
                current
            }
        }
    }
}
