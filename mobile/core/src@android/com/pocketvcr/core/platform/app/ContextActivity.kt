package com.pocketvcr.core.platform.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

internal val Context.activity: Activity?
  get() =
    when (this) {
      is Activity -> this
      is ContextWrapper -> baseContext.activity
      else -> null
    }
