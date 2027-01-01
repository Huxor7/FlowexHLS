@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.makise.xixia.data

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 本地音视频合并：视频轨直接拷贝，音频为 AAC 时直接拷贝，其它编码（MP3 / WAV 等）先经
 * Media3 Transformer 转码为 AAC，再与视频轨一起封装为 MP4。全程无原生 FFmpeg 依赖。
 */
object LocalMediaMerger {

    suspend fun merge(
        context: Context,
        videoFile: File,
        audioFile: File,
        output: File,
        cacheDir: File,
        onStage: (String) -> Unit = {},
    ): File {
        val videoContainer = TrackSource.detect(videoFile)
            ?: throw RemuxException("不支持的视频文件格式：请选择 MP4 / MOV 视频文件")
        if (videoContainer != ContainerFormat.MP4 && videoContainer != ContainerFormat.TS) {
            throw RemuxException("暂不支持该视频容器：请选择 MP4 / MOV（或 TS）视频文件")
        }
        val videoSource = TrackSource(videoFile, C.TRACK_TYPE_VIDEO, videoContainer)
        try {
            if (videoSource.peek() == null) {
                throw RemuxException("所选视频文件中没有可用的视频轨（编码可能不受支持）")
            }

            onStage("读取音频文件")
            val audioContainer = TrackSource.detect(audioFile)
                ?: throw RemuxException("不支持的音频文件格式：请选择 MP3 / M4A / AAC / FLAC 等音频")
            val probe = TrackSource(audioFile, C.TRACK_TYPE_AUDIO, audioContainer)
            var audioSource: TrackSource? = null
            var tempAac: File? = null
            try {
                val firstSample = probe.peek()
                val mime = probe.format?.sampleMimeType
                if (firstSample != null && mime == MimeTypes.AUDIO_AAC) {
                    audioSource = probe
                } else {
                    probe.close()
                    onStage("正在将音频转为 AAC…")
                    val converted = File(cacheDir, "merge_audio_${System.currentTimeMillis()}.m4a")
                    tempAac = converted
                    transcodeToAac(context, audioFile, converted)
                    val aacSource = TrackSource(converted, C.TRACK_TYPE_AUDIO, ContainerFormat.MP4)
                    if (aacSource.peek() == null) {
                        aacSource.close()
                        throw RemuxException("音频转码后没有可用的音频轨")
                    }
                    audioSource = aacSource
                }
                onStage("正在合并音视频…")
                return Mp4Remuxer.merge(output, listOf(videoSource, audioSource!!))
            } finally {
                runCatching { audioSource?.close() }
                if (audioSource !== probe) runCatching { probe.close() }
                runCatching { tempAac?.delete() }
            }
        } finally {
            runCatching { videoSource.close() }
        }
    }

    /** 使用 Media3 Transformer 将任意受支持的音频转码为 AAC（m4a 容器） */
    private suspend fun transcodeToAac(context: Context, input: File, output: File) {
        withContext(Dispatchers.Main.immediate) {
            if (output.exists()) output.delete()
            suspendCancellableCoroutine<Unit> { cont ->
                val transformer = Transformer.Builder(context)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(Unit)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException,
                        ) {
                            if (cont.isActive) {
                                cont.resumeWithException(
                                    RemuxException(
                                        "音频转码失败：${exportException.message ?: "不支持的音频编码"}",
                                        exportException,
                                    )
                                )
                            }
                        }
                    })
                    .build()
                cont.invokeOnCancellation { runCatching { transformer.cancel() } }
                try {
                    val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(input)))
                        .setRemoveVideo(true)
                        .build()
                    transformer.start(item, output.absolutePath)
                } catch (e: Exception) {
                    if (cont.isActive) {
                        cont.resumeWithException(RemuxException("无法启动音频转码：${e.message ?: "未知错误"}", e))
                    }
                }
            }
        }
        if (!output.exists() || output.length() == 0L) throw RemuxException("音频转码未生成有效文件")
    }
}
