package com.smsguard.app

import android.content.Context

fun Context.appContainer(): AppContainer =
    (applicationContext as SmsGuardApplication).appContainer
