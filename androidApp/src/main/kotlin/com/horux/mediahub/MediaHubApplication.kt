package com.horux.mediahub

import android.app.Application
import com.horux.mediahub.di.initKoin
import org.koin.core.context.startKoin

class MediaHubApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        initKoin(true)
    }

}