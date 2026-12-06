package com.wearbrowser.app.service

import com.wearbrowser.shared.CredentialPayload
import com.wearbrowser.shared.TextInputPayload
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * WearDataListenerService と UI (MainActivity / BrowserScreen) をつなぐイベントバス。
 */
object WearEventBus {
    private val _openUrlEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val openUrlEvents: SharedFlow<String> = _openUrlEvents.asSharedFlow()

    private val _fillCredentialEvents = MutableSharedFlow<CredentialPayload>(extraBufferCapacity = 8)
    val fillCredentialEvents: SharedFlow<CredentialPayload> = _fillCredentialEvents.asSharedFlow()

    private val _sendTextEvents = MutableSharedFlow<TextInputPayload>(extraBufferCapacity = 8)
    val sendTextEvents: SharedFlow<TextInputPayload> = _sendTextEvents.asSharedFlow()

    fun emitOpenUrl(url: String) {
        _openUrlEvents.tryEmit(url)
    }

    fun emitFillCredentials(payload: CredentialPayload) {
        _fillCredentialEvents.tryEmit(payload)
    }

    fun emitSendText(payload: TextInputPayload) {
        _sendTextEvents.tryEmit(payload)
    }
}
