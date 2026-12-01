package com.horux.mediahub

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform