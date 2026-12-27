package dev.mjplants

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.IOException

private const val MATCH = 1
private const val BAD_FRAME = 2
private const val FAILED = 3

// A native CPU fault cannot be caught by Kotlin. Only this private process loads ONNX.
// IPC carries a cache filename and class indices, never the bitmap or the original URI.
class RecognitionService : Service() {
    private val worker = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val endpoint = Messenger(Handler(Looper.getMainLooper()) { request ->
        val reply = request.replyTo ?: return@Handler true
        val name = request.data.getString("photo").orEmpty()
        worker.launch {
            val response = Message.obtain()
            try {
                require(name.matches(Regex("plant-[0-9a-f-]{36}\\.jpg")))
                val prediction = identifyPlant(applicationContext, File(cacheDir, name))
                response.what = if (prediction == null) BAD_FRAME else MATCH
                if (prediction != null) response.data = Bundle().apply {
                    putIntArray("results", prediction.choices.toIntArray())
                    putBoolean("uncertain", prediction.uncertain)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                response.what = FAILED
            } catch (_: LinkageError) {
                response.what = FAILED
            }
            try { reply.send(response) } catch (_: RemoteException) { /* The caller left. */ }
        }
        true
    })

    override fun onBind(intent: Intent): IBinder = endpoint.binder

    override fun onDestroy() {
        worker.cancel()
        super.onDestroy()
    }
}

internal class RecognitionConnection(private val name: String) : ServiceConnection {
    private val answer = CompletableDeferred<Prediction?>()
    private fun failed() { answer.completeExceptionally(IOException("Plant recognition unavailable")) }

    override fun onServiceConnected(component: ComponentName, binder: IBinder) {
        val reply = Messenger(Handler(Looper.getMainLooper()) { message ->
            when (message.what) {
                MATCH -> {
                    val ids = message.data.getIntArray("results")?.toList().orEmpty()
                    if (ids.isEmpty() || ids.any { it !in plantLabels.indices }) failed()
                    else answer.complete(Prediction(ids, message.data.getBoolean("uncertain")))
                }
                BAD_FRAME -> answer.complete(null)
                else -> failed()
            }
            true
        })
        try {
            Messenger(binder).send(Message.obtain().apply {
                data = Bundle().apply { putString("photo", name) }
                replyTo = reply
            })
        } catch (_: RemoteException) { failed() }
    }

    override fun onServiceDisconnected(component: ComponentName) = failed()
    override fun onBindingDied(component: ComponentName) = failed()
    override fun onNullBinding(component: ComponentName) = failed()

    suspend fun await(): Prediction? = try {
        withTimeout(30_000L) { answer.await() }
    } catch (e: TimeoutCancellationException) {
        throw IOException("Plant recognition timed out", e)
    }
}

internal suspend fun recognizePhoto(context: Context, name: String): Prediction? = withContext(Dispatchers.Main.immediate) {
    val connection = RecognitionConnection(name)
    val intent = Intent(context, RecognitionService::class.java)
    val bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
    try {
        if (!bound) throw IOException("Unable to start plant recognition")
        connection.await()
    } finally {
        context.unbindService(connection)
    }
}
