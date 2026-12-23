package com.example.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class FieldAudioRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentPath: String? = null
    private var startTimeMs: Long = 0L

    fun start(outputDir: File): Result<String> {
        return runCatching {
            stopSilently()
            outputDir.mkdirs()
            val file = File(outputDir, "${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioEncodingBitRate(96_000)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            currentPath = file.absolutePath
            startTimeMs = System.currentTimeMillis()
            file.absolutePath
        }
    }

    fun stop(): Pair<String, Int>? {
        val path = currentPath ?: return null
        val durationSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).toInt().coerceAtLeast(1)
        val ok = runCatching {
            recorder?.stop()
        }.isSuccess
        runCatching { recorder?.release() }
        recorder = null
        currentPath = null
        return if (ok && File(path).exists()) {
            path to durationSec
        } else {
            runCatching { File(path).delete() }
            null
        }
    }

    fun stopSilently() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        currentPath = null
    }
}

class FieldAudioPlayer {
    private var player: MediaPlayer? = null
    var playingId: String? = null
        private set

    fun play(
        noteId: String,
        path: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit,
    ) {
        stop()
        val file = File(path)
        if (!file.exists()) {
            onError("Ses dosyası bulunamadı.")
            return
        }
        runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener {
                stop()
                onComplete()
            }
            mp.setOnErrorListener { _, _, _ ->
                stop()
                onError("Ses dosyası oynatılamadı.")
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            playingId = noteId
        }.onFailure {
            stop()
            onError("Ses oynatma hatası: ${it.localizedMessage ?: "bilinmeyen hata"}")
        }
    }

    fun stop() {
        runCatching {
            player?.stop()
        }
        runCatching {
            player?.release()
        }
        player = null
        playingId = null
    }
}
