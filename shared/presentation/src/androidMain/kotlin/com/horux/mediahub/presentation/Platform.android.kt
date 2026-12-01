package com.horux.mediahub.presentation

import android.os.Build
import com.horux.mediahub.presentation.Platform

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()