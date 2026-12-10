package com.example.sona.storage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

fun deviceAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

fun Context.hasDeviceAudioPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, deviceAudioPermission()) ==
        PackageManager.PERMISSION_GRANTED
