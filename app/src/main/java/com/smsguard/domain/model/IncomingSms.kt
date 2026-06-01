package com.smsguard.domain.model

data class IncomingSms(
    val sender: String,
    val body: String,
    val receivedAt: Long,
)
