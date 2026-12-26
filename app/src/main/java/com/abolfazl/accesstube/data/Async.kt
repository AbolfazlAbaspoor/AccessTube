package com.abolfazl.accesstube.data

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

private val executor = Executors.newFixedThreadPool(3)
private val mainHandler = Handler(Looper.getMainLooper())

/** Runs [work] on a background thread and delivers the result on the main thread. */
fun <T> runAsync(work: () -> T, onDone: (Result<T>) -> Unit) {
    executor.execute {
        val result = runCatching(work)
        mainHandler.post { onDone(result) }
    }
}
