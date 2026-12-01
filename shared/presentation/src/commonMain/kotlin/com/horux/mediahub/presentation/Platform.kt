package com.horux.mediahub.presentation

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform