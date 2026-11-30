package com.example.myapplication.core

import android.Manifest
import android.os.Build

object Permissions {
    val notifications: String? =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null
}
