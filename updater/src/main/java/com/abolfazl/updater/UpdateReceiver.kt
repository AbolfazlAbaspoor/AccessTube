package com.abolfazl.updater

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Android's download manager says a download is finished: check the file and tell the user. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
        val pending = goAsync()
        Thread {
            try {
                UpdateManager.onDownloadComplete(context.applicationContext, id)
            } finally {
                pending.finish()
            }
        }.start()
    }
}
