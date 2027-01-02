package com.makise.xixia.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class HlsSegmentAssemblerTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun fixture(name: String): File =
        File(requireNotNull(javaClass.classLoader?.getResource("fixtures/$name")) { "缺少测试素材 $name" }.toURI())

    @Test
    fun parseIvHandlesHexAndPadding() {
        val iv = HlsSegmentAssembler.parseIv("0x0000000000000000000000000000000A")!!
        assertArrayEquals(ByteArray(15) + byteArrayOf(0x0A), iv)
        // 只有 1 位有效数字时应右对齐补零
        val short = HlsSegmentAssembler.parseIv("1")!!
        assertArrayEquals(ByteArray(15) + byteArrayOf(0x01), short)
        assertTrue(HlsSegmentAssembler.parseIv(null) == null)
        assertTrue(HlsSegmentAssembler.parseIv("zz") == null)
    }

    @Test
    fun sequenceIvIsBigEndian() {
        val iv = HlsSegmentAssembler.sequenceIv(0x0102030405060708L)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8), iv.copyOfRange(8, 16))
        assertArrayEquals(ByteArray(8), iv.copyOfRange(0, 8))
    }

    @Test
    fun assembleConcatenatesPlainSegmentsAndInitMap() {
        val dir = temp.newFolder("plain")
        val init = fixture("fmp4_init.mp4")
        val seg0 = fixture("fmp4_seg0.m4s")
        val seg1 = fixture("fmp4_seg1.m4s")
        init.copyTo(File(dir, "init_mp4"))
        seg0.copyTo(File(dir, "seg_0000.m4s"))
        seg1.copyTo(File(dir, "seg_0001.m4s"))

        val media = Playlist.Media(
            targetDuration = 2f,
            segments = listOf(
                Segment(uri = "https://example.com/a.m4s", duration = 1f),
                Segment(uri = "https://example.com/b.m4s", duration = 1f),
            ),
            initMap = InitMap(uri = "https://example.com/init.mp4", byteRange = null),
            key = null,
            isEndList = true,
        )
        val out = File(temp.root, "assembled.mp4")
        HlsSegmentAssembler.assemble(media, dir, out)

        val expected = init.readBytes() + seg0.readBytes() + seg1.readBytes()
        assertArrayEquals(expected, out.readBytes())
    }

    @Test
    fun assembleDecryptsAes128SegmentsWithExplicitIv() {
        val dir = temp.newFolder("aes")
        val key = ByteArray(16) { (0x10 + it).toByte() }
        File(dir, "key_0.bin").writeBytes(key)
        val ivHex = "0x0000000000000000000000000000002A"
        val iv = ByteArray(16).also { it[15] = 0x2A }

        val plain = fixture("video.ts").readBytes()
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        val encrypted = cipher.doFinal(plain)
        // 密文按 TS 扩展名保存（HLS 加密分片文件名通常仍为 .ts）
        File(dir, "seg_0000.ts").writeBytes(encrypted)

        val media = Playlist.Media(
            targetDuration = 2f,
            segments = listOf(
                Segment(
                    uri = "https://example.com/seg0.ts",
                    duration = 2f,
                    key = KeyInfo(method = "AES-128", uri = "https://example.com/k.bin", iv = ivHex),
                ),
            ),
            initMap = null,
            key = null,
            isEndList = true,
        )
        val out = File(temp.root, "decrypted.ts")
        HlsSegmentAssembler.assemble(media, dir, out)
        assertArrayEquals(plain, out.readBytes())
    }

    @Test
    fun assembleDecryptsUsingSequenceNumberWhenIvMissing() {
        val dir = temp.newFolder("aes_seq")
        val key = ByteArray(16) { (0x33 + it).toByte() }
        File(dir, "key_0.bin").writeBytes(key)
        val mediaSequence = 5
        val iv = HlsSegmentAssembler.sequenceIv(mediaSequence.toLong())

        val plain = fixture("audio.ts").readBytes()
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        File(dir, "seg_0000.ts").writeBytes(cipher.doFinal(plain))

        val media = Playlist.Media(
            targetDuration = 2f,
            segments = listOf(
                Segment(
                    uri = "https://example.com/a0.ts",
                    duration = 2f,
                    key = KeyInfo(method = "AES-128", uri = "https://example.com/k.bin", iv = null),
                ),
            ),
            initMap = null,
            key = null,
            isEndList = true,
            mediaSequence = mediaSequence,
        )
        val out = File(temp.root, "decrypted_audio.ts")
        HlsSegmentAssembler.assemble(media, dir, out)
        assertArrayEquals(plain, out.readBytes())
    }

    @Test
    fun assembleReportsRemuxExceptionWhenAesSegmentCorrupted() {
        val dir = temp.newFolder("aes_bad")
        val key = ByteArray(16) { (0x55 + it).toByte() }
        File(dir, "key_0.bin").writeBytes(key)
        val ivHex = "0x00000000000000000000000000000001"
        // 固定内容不是该密钥 / IV 下的合法 AES-CBC/PKCS5 密文
        File(dir, "seg_0000.ts").writeBytes(ByteArray(64) { 0x7F })

        val media = Playlist.Media(
            targetDuration = 2f,
            segments = listOf(
                Segment(
                    uri = "https://example.com/seg0.ts",
                    duration = 2f,
                    key = KeyInfo(method = "AES-128", uri = "https://example.com/k.bin", iv = ivHex),
                ),
            ),
            initMap = null,
            key = null,
            isEndList = true,
        )
        val out = File(temp.root, "bad_out.ts")
        var failed = false
        try {
            HlsSegmentAssembler.assemble(media, dir, out)
        } catch (e: RemuxException) {
            failed = true
        }
        assertTrue("损坏的 AES-128 分片应抛出 RemuxException", failed)
    }
}
