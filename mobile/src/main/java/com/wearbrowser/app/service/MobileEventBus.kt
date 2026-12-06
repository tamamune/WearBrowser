package com.wearbrowser.app.service

import com.wearbrowser.shared.CredentialRequest
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * MobileDataListenerService と UI をつなぐイベントバス。
 */
object MobileEventBus {
    private val _latestCredentialRequest = MutableStateFlow<CredentialRequest?>(null)
    val latestCredentialRequest: StateFlow<CredentialRequest?> = _latestCredentialRequest.asStateFlow()

    private val _pongEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val pongEvents: SharedFlow<String> = _pongEvents.asSharedFlow()

    fun emitCredentialRequest(request: CredentialRequest) {
        _latestCredentialRequest.value = request
    }

    fun clearCredentialRequest() {
        _latestCredentialRequest.value = null
    }

    fun emitPong(nodeId: String) {
        _pongEvents.tryEmit(nodeId)
    }
}
