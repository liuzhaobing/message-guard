package com.smsguard.domain.repository

import com.smsguard.domain.model.SystemStatus

interface SystemStatusRepository {
    fun getSystemStatus(): SystemStatus
}
