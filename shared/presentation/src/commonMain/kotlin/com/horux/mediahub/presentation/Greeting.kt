package com.horux.mediahub.presentation

import com.horux.mediahub.domain.sayHello

class Greeting {
    private val platform = getPlatform()

    fun greet(): String {
        return sayHello(platform.name)
    }
}