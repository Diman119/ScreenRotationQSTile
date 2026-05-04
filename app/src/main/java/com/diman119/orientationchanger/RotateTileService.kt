package com.diman119.orientationchanger

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.net.toUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class RotateTileService : TileService() {
    private val rotateJobScope = CoroutineScope(Dispatchers.IO)
    private var rotateJob: Job? = null
    private var pendingRotationSteps = 0

    val currentRotation: Int
        get() = try {
            Settings.System.getInt(contentResolver, Settings.System.USER_ROTATION)
        } catch (_: Exception) {
            0
        }

    val nextRotation
        get() = (currentRotation + pendingRotationSteps) and 0b11  // % 4 that works for negatives

    override fun onClick() {
        super.onClick()

        if (!Settings.System.canWrite(applicationContext)) {
            qsTile.state = Tile.STATE_INACTIVE
            openWriteSettingsPage(applicationContext)
        } else {
            qsTile.state = Tile.STATE_ACTIVE
            launchRotateJob()
        }

        qsTile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openWriteSettingsPage(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = "package:${context.packageName}".toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapse(intent)
        }
    }

    private fun launchRotateJob() {
        rotateJob?.let {
            runBlocking {
                it.cancel()
                it.join()
            }
        }

        pendingRotationSteps += 1
        val next = nextRotation

        qsTile.icon = Icon.createWithResource(applicationContext, icons[next])
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            qsTile.subtitle = "${next * 90}°"
        }

        rotateJob = rotateJobScope.launch {
            delay(750)
            rotate(next)
            pendingRotationSteps = 0
        }
    }

    private fun rotate(targetRotation: Int) {
        Settings.System.putInt(contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0)
        Settings.System.putInt(contentResolver, Settings.System.USER_ROTATION, targetRotation)
    }

    companion object {
        private val icons = listOf(
            R.drawable.phone_0,
            R.drawable.phone_90,
            R.drawable.phone_180,
            R.drawable.phone_270,
        )
    }
}