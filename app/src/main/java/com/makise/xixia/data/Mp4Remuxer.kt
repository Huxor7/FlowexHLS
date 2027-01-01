@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.makise.xixia.data

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.extractor.ts.TsExtractor
import androidx.media3.muxer.BufferInfo
import androidx.media3.muxer.Mp4Muxer
import androidx.media3.muxer.Muxer
import androidx.media3.muxer.SeekableMuxerOutput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

/**
 * 纯 Java/Media3 实现的 MP4 封装器：读取已下载的 TS / fMP4 媒体分片（或本地视频/音频文件），
 * 通过 Media3 Extractor 解复用后交给 Mp4Muxer 重新封装为 MP4。
 *
 * 不使用任何原生 FFmpeg 库，从而避免 16 KB 页大小设备上原生库无法加载的问题。
 */
class RemuxException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** 媒体容器类型：用于为不同来源选择正确的 Media3 解复用器 */
enum class ContainerFormat { AUTO, TS, MP4, FMP4, MATROSKA, ADTS, MP3 }

/** 单条媒体轨的样本来源（一个文件只取其中一条指定类型的轨道） */
class TrackSource(
    val file: File,
    val wantedType: Int,
    container: ContainerFormat = ContainerFormat.AUTO,
) : AutoCloseable {

    class Sample(val timeUs: Long, val flags: Int, val data: ByteArray)

    var format: Format? = null
        private set
    val isTs: Boolean
    private val fileLength = file.length()
    private var dataSource: FileDataSource? = null
    private var input: ExtractorInput? = null
    private var extractor: Extractor? = null
    private val queue = ArrayDeque<Sample>()
    private val positionHolder = PositionHolder()
    private var eof = false
    private var trackSelected = false
    private var pendingPeek: Sample? = null

    init {
        if (fileLength <= 0L) throw RemuxException("媒体文件为空：${file.name}")
        val resolved = if (container == ContainerFormat.AUTO) {
            detect(file) ?: throw RemuxException("无法识别的媒体文件格式：${file.name}")
        } else container
        isTs = resolved == ContainerFormat.TS
        val ext: Extractor = when (resolved) {
            ContainerFormat.TS -> TsExtractor(
                TsExtractor.MODE_HLS,
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES,
                TsExtractor.DEFAULT_TIMESTAMP_SEARCH_BYTES,
            )
            ContainerFormat.MP4 -> Mp4Extractor()
            ContainerFormat.FMP4 -> FragmentedMp4Extractor()
            ContainerFormat.MATROSKA -> MatroskaExtractor()
            ContainerFormat.ADTS -> AdtsExtractor()
            ContainerFormat.MP3 -> Mp3Extractor()
            ContainerFormat.AUTO -> Mp4Extractor()
        }
        extractor = ext
        openAt(0L)
        ext.init(Output())
        // 与 ExoPlayer 一致：非 HLS 模式（Mp4Extractor 等）init 后需先 seek 到起点才会进入读取状态；
        // TsExtractor 的 MODE_HLS 不支持 seek
        if (ext !is TsExtractor) ext.seek(0L, 0L)
    }

    /** 预看下一条样本（不消费），用于提前判断轨道是否存在 */
    fun peek(): Sample? {
        pendingPeek?.let { return it }
        val sample = next() ?: return null
        pendingPeek = sample
        return sample
    }

    /** 取出下一条样本；流结束时返回 null */
    fun next(): Sample? {
        pendingPeek?.let { pendingPeek = null; return it }
        while (queue.isEmpty() && !eof) {
            val ext = extractor ?: return null
            val result = try {
                ext.read(input ?: return null, positionHolder)
            } catch (e: EOFException) {
                eof = true
                return null
            }
            when (result) {
                Extractor.RESULT_END_OF_INPUT -> eof = true
                Extractor.RESULT_SEEK -> reposition(positionHolder.position)
                else -> Unit
            }
        }
        return queue.removeFirstOrNull()
    }

    override fun close() {
        runCatching { extractor?.release() }
        runCatching { dataSource?.close() }
        extractor = null
        dataSource = null
        input = null
        queue.clear()
    }

    private fun openAt(position: Long) {
        runCatching { dataSource?.close() }
        val source = FileDataSource()
        val dataSpec = DataSpec(Uri.fromFile(file), position, C.LENGTH_UNSET.toLong())
        source.open(dataSpec)
        dataSource = source
        input = DefaultExtractorInput(source, position, fileLength)
    }

    private fun reposition(position: Long) {
        val current = input?.position ?: 0L
        if (position == current) return
        if (position > current && position <= fileLength) {
            var remaining = position - current
            while (remaining > 0) {
                val step = minOf(remaining, 1L shl 30).toInt()
                input?.skipFully(step)
                remaining -= step
            }
        } else {
            openAt(position.coerceIn(0L, fileLength))
        }
    }

    private inner class Output : ExtractorOutput {
        private val outputs = HashMap<Int, TrackOutputImpl>()

        override fun track(id: Int, type: Int): TrackOutput =
            outputs.getOrPut(id) { TrackOutputImpl(type) }

        override fun endTracks() = Unit
        override fun seekMap(seekMap: SeekMap) = Unit
    }

    private inner class TrackOutputImpl(private val type: Int) : TrackOutput {
        // 目标轨道从第一块数据起就要缓存：H264Reader 会先回调 sampleData，解析到 SPS/PPS 后才回调 format，
        // 若等 format 后再接收会丢掉首个关键帧的开头数据（导致部分视频无法解码、封面变绿）
        private val active = type == wantedType
        /** 已接收但尚未归属到具体样本的字节区间 [dataStart, dataEnd) */
        private var buffer = ByteArray(0)
        private var dataStart = 0
        private var dataEnd = 0
        private val discard = ByteArray(64 * 1024)

        override fun format(format: Format) {
            if (active && this@TrackSource.format == null) {
                this@TrackSource.format = format
            }
        }

        private fun ensureSpace(extra: Int) {
            if (dataEnd + extra <= buffer.size) return
            if (dataStart > 0) {
                val len = dataEnd - dataStart
                System.arraycopy(buffer, dataStart, buffer, 0, len)
                dataStart = 0
                dataEnd = len
            }
            if (dataEnd + extra > buffer.size) {
                var newSize = maxOf(buffer.size * 2, 64 * 1024)
                while (newSize < dataEnd + extra) newSize *= 2
                buffer = buffer.copyOf(newSize)
            }
        }

        override fun sampleData(
            input: DataReader,
            length: Int,
            allowEndOfInput: Boolean,
            sampleDataPart: Int,
        ): Int {
            if (!active) {
                val read = input.read(discard, 0, minOf(length, discard.size))
                if (read == C.RESULT_END_OF_INPUT) {
                    if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                    throw EOFException()
                }
                return read
            }
            ensureSpace(length)
            val read = input.read(buffer, dataEnd, length)
            if (read == C.RESULT_END_OF_INPUT) {
                if (allowEndOfInput) return C.RESULT_END_OF_INPUT
                throw EOFException()
            }
            dataEnd += read
            return read
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            if (!active) {
                data.skipBytes(length)
                return
            }
            ensureSpace(length)
            System.arraycopy(data.data, data.position, buffer, dataEnd, length)
            data.skipBytes(length)
            dataEnd += length
        }

        override fun sampleMetadata(
            timeUs: Long,
            flags: Int,
            size: Int,
            offset: Int,
            cryptoData: TrackOutput.CryptoData?,
        ) {
            if (!active) return
            if (cryptoData != null) {
                throw RemuxException("该视频流使用了加密保护（SAMPLE-AES / CENC），暂不支持转换为 MP4")
            }
            // offset 表示在此样本之后又收到的字节数（属于下一个样本的前缀），需要保留在缓冲区尾部
            if (size <= 0) {
                dataStart = (dataEnd - offset).coerceIn(dataStart, dataEnd)
                return
            }
            val end = dataEnd - offset
            val start = end - size
            if (start < dataStart || end > dataEnd) {
                // 元数据与已缓存字节不一致（例如容器截断），丢弃该样本并保留尾部前缀
                dataStart = (dataEnd - offset).coerceIn(dataStart, dataEnd)
                return
            }
            queue.addLast(Sample(timeUs, flags, buffer.copyOfRange(start, end)))
            dataStart = end
        }
    }

    companion object {
        /** 通过同步字节判断是否为 MPEG-TS 文件 */
        fun sniffTs(file: File): Boolean {
            val length = file.length()
            if (length < 188) return false
            val head = ByteArray(188 * 2)
            val read = file.inputStream().use { it.read(head) }
            if (read <= 0) return false
            if (head[0] != 0x47.toByte()) return false
            if (read > 188 && head[188] != 0x47.toByte()) return false
            return true
        }

        /** 通过文件头魔数识别常见容器，无法识别时返回 null */
        fun detect(file: File): ContainerFormat? {
            if (file.length() < 12) return null
            val head = ByteArray(16)
            val read = file.inputStream().use { it.read(head) }
            if (read < 4) return null
            if (sniffTs(file)) return ContainerFormat.TS
            if (read >= 8) {
                val box = String(head, 4, 4, Charsets.US_ASCII)
                if (box in setOf("ftyp", "moov", "mdat", "free", "wide", "styp")) return ContainerFormat.MP4
            }
            if (head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() && head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte()) {
                return ContainerFormat.MATROSKA
            }
            val b0 = head[0].toInt() and 0xFF
            val b1 = head[1].toInt() and 0xFF
            if (b0 == 0xFF && (b1 and 0xF6) == 0xF0) return ContainerFormat.ADTS
            if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return ContainerFormat.MP3
            if (b0 == 0x49 && b1 == 0x44 && head[2] == 0x33.toByte()) return ContainerFormat.MP3 // "ID3"
            return null
        }
    }
}

object Mp4Remuxer {

    /**
     * 将若干条轨道（视频/音频）重新封装为 MP4。
     * 每条轨道内部保持解码顺序，仅按时间戳在轨道之间交错写入。
     */
    suspend fun merge(
        output: File,
        tracks: List<TrackSource>,
        onProgress: ((Float) -> Unit)? = null,
    ): File = withContext(Dispatchers.IO) {
        require(tracks.isNotEmpty()) { "没有可封装的轨道" }
        output.parentFile?.mkdirs()
        val temp = File(output.parentFile, "${output.name}.part")
        if (temp.exists()) temp.delete()

        var muxer: Muxer? = null
        try {
            val heads = ArrayList<TrackSource.Sample>(tracks.size)
            tracks.forEach { track ->
                val head = track.next() ?: throw RemuxException(
                    if (track.format == null) {
                        if (track.wantedType == C.TRACK_TYPE_VIDEO) "未在分片中找到可用的视频轨（编码可能不受支持）"
                        else "未在分片中找到可用的音频轨（编码可能不受支持）"
                    } else "轨道中没有可用的媒体帧"
                )
                heads += head
            }
            tracks.forEach { track ->
                if (track.format == null) throw RemuxException("轨道缺少编码信息，无法封装")
            }

            // Media3 的 TS / MP4 / fMP4 解复用器都会把 H.264/H.265 样本输出为 Annex-B 起始码格式，
            // Mp4Muxer 默认的 AnnexBToAvccConverter 会将其转换为 MP4 所需的 AVCC（长度前缀）格式
            val created = Mp4Muxer.Builder(SeekableMuxerOutput.of(FileOutputStream(temp))).build()
            muxer = created

            val trackIds = IntArray(tracks.size)
            tracks.forEachIndexed { index, track ->
                val format = track.format!!
                trackIds[index] = try {
                    created.addTrack(format)
                } catch (e: Exception) {
                    val kind = if (format.sampleMimeType?.startsWith("video/") == true) "视频" else "音频"
                    throw RemuxException("无法写入${kind}轨（${format.sampleMimeType ?: "未知编码"} 不受 MP4 支持）", e)
                }
            }

            val baseUs = heads.minOf { it.timeUs }
            val nextSamples = arrayOfNulls<TrackSource.Sample>(tracks.size)
            heads.forEachIndexed { index, sample -> nextSamples[index] = sample }
            val firstWritten = BooleanArray(tracks.size)
            var written = 0L
            var lastReportedMb = -1

            while (true) {
                coroutineContext.ensureActive()
                // 选出时间戳最小的未结束轨道
                var pick = -1
                var pickTime = Long.MAX_VALUE
                for (i in tracks.indices) {
                    val sample = nextSamples[i] ?: continue
                    if (pick < 0 || sample.timeUs < pickTime) {
                        pick = i
                        pickTime = sample.timeUs
                    }
                }
                if (pick < 0) break

                val sample = nextSamples[pick]!!
                val pts = (sample.timeUs - baseUs).coerceAtLeast(0L)
                var flags = sample.flags and C.BUFFER_FLAG_KEY_FRAME
                // Mp4Muxer 会丢弃首个关键帧之前的视频样本；部分流首帧为非 IDR 的 I 帧，
                // 这里把视频轨的首个样本视为同步帧，避免整段片头被丢弃
                if (!firstWritten[pick]) {
                    firstWritten[pick] = true
                    if (tracks[pick].wantedType == C.TRACK_TYPE_VIDEO) flags = flags or C.BUFFER_FLAG_KEY_FRAME
                }
                try {
                    created.writeSampleData(
                        trackIds[pick],
                        ByteBuffer.wrap(sample.data).order(ByteOrder.LITTLE_ENDIAN),
                        BufferInfo(pts, sample.data.size, flags),
                    )
                } catch (e: Exception) {
                    throw RemuxException("封装样本失败（时间戳 ${pts}us）：${e.message ?: "未知错误"}", e)
                }
                written += sample.data.size
                nextSamples[pick] = tracks[pick].next()

                if (onProgress != null) {
                    val mb = (written / (1024 * 1024)).toInt()
                    if (mb != lastReportedMb) {
                        lastReportedMb = mb
                        onProgress(mb.toFloat())
                    }
                }
            }

            created.close()
            muxer = null

            if (!temp.exists() || temp.length() == 0L) throw RemuxException("封装未生成有效文件，请检查分片是否完整")
            if (output.exists()) output.delete()
            if (!temp.renameTo(output)) {
                temp.copyTo(output, overwrite = true)
                temp.delete()
            }
            if (onProgress != null) onProgress(-1f)
            output
        } catch (e: RemuxException) {
            runCatching { muxer?.close() }
            runCatching { temp.delete() }
            throw e
        } catch (e: kotlinx.coroutines.CancellationException) {
            runCatching { muxer?.close() }
            runCatching { temp.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { muxer?.close() }
            runCatching { temp.delete() }
            throw RemuxException("封装 MP4 失败：${e.message ?: e.javaClass.simpleName}", e)
        }
    }
}
