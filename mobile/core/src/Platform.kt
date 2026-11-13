package com.pocketvcr

interface Platform {
  val name: String
}

expect fun getPlatform(): Platform
