package com.audra.music.data.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.util.Log
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed class AppUpdateInstallEvent {
    data object ConfirmationLaunched : AppUpdateInstallEvent()
    data object Succeeded : AppUpdateInstallEvent()
    data object Cancelled : AppUpdateInstallEvent()
    data class Failed(
        val message: String,
        val isSignatureConflict: Boolean = false,
        val shouldRedownload: Boolean = false
    ) : AppUpdateInstallEvent()
    data object AppResumed : AppUpdateInstallEvent()
}

object AppUpdateInstallBus {
    private val _events = MutableSharedFlow<AppUpdateInstallEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AppUpdateInstallEvent> = _events.asSharedFlow()

    fun emit(event: AppUpdateInstallEvent) {
        _events.tryEmit(event)
    }

    fun notifyAppResumed() {
        _events.tryEmit(AppUpdateInstallEvent.AppResumed)
    }
}

/**
 * Receives real install outcomes from Android's [PackageInstaller.Session.commit] so Audra
 * never silently loops on a failed, canceled, corrupted, or signature-mismatched APK install.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "AudraUpdateReceiver"
        const val ACTION_INSTALL_RESULT = "com.audra.music.action.APP_UPDATE_INSTALL_RESULT"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val rawMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        Log.i(TAG, "PackageInstaller status=$status message=$rawMessage")

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java
                )
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching {
                        context.startActivity(confirmIntent)
                        AppUpdateInstallBus.emit(AppUpdateInstallEvent.ConfirmationLaunched)
                    }.onFailure { e ->
                        Log.e(TAG, "Failed to launch installer confirmation", e)
                        AppUpdateInstallBus.emit(
                            AppUpdateInstallEvent.Failed(
                                message = "Could not open Android's install prompt. Tap Try again to retry."
                            )
                        )
                    }
                } else {
                    AppUpdateInstallBus.emit(
                        AppUpdateInstallEvent.Failed(
                            message = "Android did not provide an install confirmation dialog. Tap Try again."
                        )
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                AppUpdateManager.clearCachedUpdates(context)
                AppUpdateInstallBus.emit(AppUpdateInstallEvent.Succeeded)
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                AppUpdateInstallBus.emit(AppUpdateInstallEvent.Cancelled)
            }

            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                val lower = rawMessage.lowercase()
                val isSigConflict = lower.contains("signature") ||
                    lower.contains("cert") ||
                    lower.contains("update_incompatible") ||
                    lower.contains("conflict") ||
                    rawMessage.isBlank()
                AppUpdateInstallBus.emit(
                    AppUpdateInstallEvent.Failed(
                        message = if (isSigConflict) {
                            "Your current copy of Audra was signed with an older key, so Android blocked an in-place update. Uninstall Audra once and install the latest APK — future updates will work seamlessly."
                        } else {
                            "Installation conflicted with the installed app. Tap Try again or reinstall the latest APK."
                        },
                        isSignatureConflict = isSigConflict,
                        shouldRedownload = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_STORAGE -> {
                AppUpdateInstallBus.emit(
                    AppUpdateInstallEvent.Failed(
                        message = "Not enough storage space to install the update. Free up some space and tap Try again.",
                        shouldRedownload = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INVALID -> {
                AppUpdateManager.clearCachedUpdates(context)
                AppUpdateInstallBus.emit(
                    AppUpdateInstallEvent.Failed(
                        message = "The downloaded update package is invalid or incomplete. Tap Try again to re-download.",
                        shouldRedownload = true
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> {
                AppUpdateInstallBus.emit(
                    AppUpdateInstallEvent.Failed(
                        message = "This update package isn't compatible with your device or Android version.",
                        shouldRedownload = false
                    )
                )
            }

            PackageInstaller.STATUS_FAILURE_BLOCKED -> {
                AppUpdateInstallBus.emit(
                    AppUpdateInstallEvent.Failed(
                        message = "Installation was blocked by Android security settings or Play Protect. Allow Audra to install apps and tap Try again.",
                        shouldRedownload = false
                    )
                )
            }

            else -> {
                val detail = rawMessage
                    .substringAfter(':', rawMessage)
                    .trim()
                    .takeIf { it.isNotBlank() && it.length <= 120 }
                val friendly = if (detail != null) {
                    "Installation failed ($detail). Tap Try again to retry."
                } else {
                    "Installation couldn't complete. Tap Try again to retry."
                }
                AppUpdateInstallBus.emit(
                    AppUpdateInstallEvent.Failed(
                        message = friendly,
                        shouldRedownload = false
                    )
                )
            }
        }
    }
}
