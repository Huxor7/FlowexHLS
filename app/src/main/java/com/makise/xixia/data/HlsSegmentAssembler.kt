package com.makise.xixia.data

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URI
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * 将已下载的一路 HLS 媒体分片按顺序拼接成单个媒体文件（TS 直接拼接，fMP4 先写 init 段），
 * 遇到 AES-128 加密分片时在本地解密，结果可直接交给 [Mp4Remuxer] 封装为 MP4。
 */
object HlsSegmentAssembler {

    /**
     * @param media 已下载的媒体播放列表信息
     * @param dir 该路媒体分片所在目录（与 DownloadEngine.downloadStream 的落盘命名约定一致）
     * @param output 拼接后的目标文件
     */
    fun assemble(media: Playlist.Media, dir: File, output: File) {
        val keyNames = LinkedHashMap<String, String>()
        media.segments.forEach { seg ->
            seg.key?.uri?.let { uri -> if (!keyNames.containsKey(uri)) keyNames[uri] = "key_${keyNames.size}.bin" }
        }

        output.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(output), 128 * 1024).use { out ->
            media.initMap?.let { map ->
                val initFile = File(dir, "init_${extensionOf(map.uri)}")
                if (!initFile.exists() || initFile.length() == 0L) {
                    throw RemuxException("缺少初始化分片（EXT-X-MAP），无法封装；请重新下载该视频")
                }
                initFile.inputStream().use { it.copyTo(out) }
            }
            media.segments.forEachIndexed { index, seg ->
                val file = File(dir, "seg_%04d.%s".format(index, extensionOf(seg.uri)))
                if (!file.exists() || file.length() == 0L) {
                    throw RemuxException("第 ${index + 1} 个分片文件缺失，请重新下载该视频")
                }
                val key = seg.key
                if (key != null) {
                    if (!key.isSupported) {
                        throw RemuxException(
                            "该视频使用 ${key.method} 加密，暂不支持转换为 MP4；可关闭「自动合并为 MP4」保留 m3u8 分片"
                        )
                    }
                    val keyFile = File(dir, keyNames[key.uri] ?: "key_0.bin")
                    val keyBytes = if (keyFile.exists()) keyFile.readBytes() else ByteArray(0)
                    if (keyBytes.size != 16) {
                        throw RemuxException("AES-128 密钥文件无效，无法解密分片")
                    }
                    val iv = parseIv(key.iv) ?: sequenceIv(media.mediaSequence.toLong() + index)
                    decryptTo(file, keyBytes, iv, out)
                } else {
                    file.inputStream().use { it.copyTo(out) }
                }
            }
        }
        if (!output.exists() || output.length() == 0L) throw RemuxException("拼接分片失败，未生成有效媒体数据")
    }

    /** 流式解密：CipherInputStream 边读边写，避免超大分片整块读入内存导致 OOM */
    private fun decryptTo(inputFile: File, key: ByteArray, iv: ByteArray, out: BufferedOutputStream) {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        try {
            FileInputStream(inputFile).use { fileIn ->
                CipherInputStream(fileIn, cipher).use { plain ->
                    plain.copyTo(out, 128 * 1024)
                }
            }
        } catch (e: RemuxException) {
            throw e
        } catch (e: Exception) {
            throw RemuxException("AES-128 解密失败：密钥或 IV 与分片不匹配", e)
        }
    }

    /** 解析 #EXT-X-KEY 中的十六进制 IV（允许带 0x 前缀、长度为奇数或不足 32 位） */
    internal fun parseIv(raw: String?): ByteArray? {
        if (raw.isNullOrBlank()) return null
        var hex = raw.trim().removePrefix("0x").removePrefix("0X").replace(" ", "")
        if (hex.isEmpty() || hex.length > 32) return null
        if (hex.any { it !in "0123456789abcdefABCDEF" }) return null
        if (hex.length % 2 == 1) hex = "0$hex"
        val bytes = ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        if (bytes.size == 16) return bytes
        val padded = ByteArray(16)
        System.arraycopy(bytes, 0, padded, 16 - bytes.size, bytes.size)
        return padded
    }

    /** 未显式给出 IV 时，按 HLS 规范用媒体序列号生成 16 字节大端 IV */
    internal fun sequenceIv(sequence: Long): ByteArray = ByteArray(16).also { out ->
        for (i in 0 until 8) {
            out[15 - i] = ((sequence ushr (8 * i)) and 0xFF).toByte()
        }
    }

    private fun extensionOf(uri: String): String {
        val path = try { URI.create(uri).path } catch (_: Exception) { uri }
        val ext = path.substringAfterLast('.', "").lowercase()
        return if (ext.length in 2..5 && ext.all { it.isLetterOrDigit() }) ext else "ts"
    }
}
