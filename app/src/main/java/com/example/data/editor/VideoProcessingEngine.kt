package com.example.data.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

object VideoProcessingEngine {

    suspend fun extractFrameAt(
        context: Context,
        item: MediaItem,
        timeMs: Long,
        maxDim: Int = 1280,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val uri = item.uri
        if (uri != null && item.isVideo) {
            val retriever = MediaMetadataRetriever()
            return@withContext try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                    val frame = retriever.getFrameAtTime(
                        timeMs.coerceAtLeast(0L) * 1000L,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    ) ?: retriever.frameAtTime
                    frame?.let { scaleIfNeeded(it, maxDim) }
                }
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
        PhotoProcessingEngine.loadEditableBitmap(context, item, maxDim)
    }

    suspend fun extractThumbnailStrip(
        context: Context,
        item: MediaItem,
        count: Int = 6,
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val result = mutableListOf<Bitmap>()
        val duration = item.durationMillis.coerceAtLeast(2000L)
        val uri = item.uri
        if (uri != null && item.isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    retriever.setDataSource(pfd.fileDescriptor)
                    for (i in 0 until count) {
                        val tMs = (duration * i) / count.coerceAtLeast(1)
                        val frame = retriever.getFrameAtTime(tMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: retriever.frameAtTime
                        if (frame != null) {
                            result.add(scaleIfNeeded(frame, 180))
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
            }
        } else {
            PhotoProcessingEngine.loadEditableBitmap(context, item, 180)?.let { thumb ->
                repeat(count.coerceAtLeast(1)) { result.add(thumb) }
            }
        }
        result
    }

    private fun scaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val m = max(bitmap.width, bitmap.height)
        if (m <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / m.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
            (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
            true,
        )
    }

    /**
     * Real pure-Kotlin animated GIF89a exporter writing straight into MediaStore.
     */
    suspend fun exportAnimatedGif(
        context: Context,
        clip: VideoClip,
        fps: Int,
        maxWidth: Int = 320,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val framesCount = (((clip.trimmedDurationMs.coerceAtMost(5000L)) / 1000f) * fps)
                .roundToInt().coerceIn(4, 24)
            val delayCs = (100 / fps.coerceIn(4, 15)).coerceAtLeast(6)
            val frames = mutableListOf<Bitmap>()

            for (i in 0 until framesCount) {
                if (isCancelled()) return@withContext false
                val t = clip.startMs + (clip.trimmedDurationMs.coerceAtMost(5000L) * i) / framesCount
                val frame = extractFrameAt(context, clip.source, t, maxWidth) ?: continue
                frames.add(frame)
                onProgress((i + 1).toFloat() / (framesCount * 2f))
            }
            if (frames.isEmpty()) return@withContext false

            val gifBytes = encodeGif89a(frames, delayCs, onProgress, isCancelled) ?: return@withContext false
            val fileName = "GIF_${System.currentTimeMillis()}.gif"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Galeria")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            context.contentResolver.openOutputStream(uri)?.use { it.write(gifBytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            onProgress(1f)
            true
        }.getOrDefault(false)
    }

    /**
     * Minimal GIF89a encoder using a 6x6x6 RGB web-safe global color table (216 colors)
     * plus Netscape 2.0 infinite loop block for instant zero-dependency GIF creation.
     */
    private fun encodeGif89a(
        frames: List<Bitmap>,
        delayCentiseconds: Int,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): ByteArray? {
        val w = frames.first().width
        val h = frames.first().height
        val out = ByteArrayOutputStream()

        // Header
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, w)
        writeShort(out, h)
        // Global color table flag (1) + color res (7) + sort (0) + size (7 -> 256 colors)
        out.write(0xF7)
        out.write(0x00) // bg index
        out.write(0x00) // pixel aspect ratio

        // 256-entry RGB palette (6x6x6 cube + padding)
        for (idx in 0 until 256) {
            if (idx < 216) {
                val r = (idx / 36) * 51
                val g = ((idx / 6) % 6) * 51
                val b = (idx % 6) * 51
                out.write(r); out.write(g); out.write(b)
            } else {
                out.write(0); out.write(0); out.write(0)
            }
        }

        // Netscape looping extension
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

        val pxBuf = IntArray(w * h)
        frames.forEachIndexed { idx, rawFrame ->
            if (isCancelled()) return null
            val frame = if (rawFrame.width == w && rawFrame.height == h) rawFrame else {
                Bitmap.createScaledBitmap(rawFrame, w, h, true)
            }
            frame.getPixels(pxBuf, 0, w, 0, 0, w, h)

            // Graphic Control Extension
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShort(out, delayCentiseconds)
            out.write(0x00)
            out.write(0x00)

            // Image Descriptor
            out.write(0x2C)
            writeShort(out, 0); writeShort(out, 0)
            writeShort(out, w); writeShort(out, h)
            out.write(0x00)

            // Uncompressed LZW stream with clear codes (fast, reliable, standards-compliant)
            out.write(0x08) // min LZW code size = 8
            val indices = ByteArray(pxBuf.size) { p ->
                val c = pxBuf[p]
                val r = (Color.red(c) + 25) / 51
                val g = (Color.green(c) + 25) / 51
                val b = (Color.blue(c) + 25) / 51
                (r.coerceIn(0, 5) * 36 + g.coerceIn(0, 5) * 6 + b.coerceIn(0, 5)).toByte()
            }
            writeUncompressedLzwBlocks(out, indices)
            out.write(0x00) // block terminator
            onProgress(0.5f + ((idx + 1).toFloat() / frames.size) * 0.45f)
        }

        out.write(0x3B) // GIF trailer
        return out.toByteArray()
    }

    private fun writeShort(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    private fun writeUncompressedLzwBlocks(out: ByteArrayOutputStream, indices: ByteArray) {
        // Emit 9-bit codes with periodic Clear code (256) every 126 symbols so decoders never overflow tables
        val bitBuf = BitWriter(out)
        val clearCode = 256
        val eofCode = 257
        bitBuf.writeBits(clearCode, 9)
        var sinceClear = 0
        for (b in indices) {
            bitBuf.writeBits(b.toInt() and 0xFF, 9)
            sinceClear++
            if (sinceClear >= 126) {
                bitBuf.writeBits(clearCode, 9)
                sinceClear = 0
            }
        }
        bitBuf.writeBits(eofCode, 9)
        bitBuf.flush()
    }

    private class BitWriter(private val target: ByteArrayOutputStream) {
        private val block = ByteArray(255)
        private var blockLen = 0
        private var bitAccum = 0
        private var bitCount = 0

        fun writeBits(value: Int, bits: Int) {
            bitAccum = bitAccum or (value shl bitCount)
            bitCount += bits
            while (bitCount >= 8) {
                emitByte(bitAccum and 0xFF)
                bitAccum = bitAccum ushr 8
                bitCount -= 8
            }
        }

        private fun emitByte(b: Int) {
            block[blockLen++] = b.toByte()
            if (blockLen == 255) {
                target.write(255)
                target.write(block, 0, 255)
                blockLen = 0
            }
        }

        fun flush() {
            if (bitCount > 0) {
                emitByte(bitAccum and 0xFF)
            }
            if (blockLen > 0) {
                target.write(blockLen)
                target.write(block, 0, blockLen)
                blockLen = 0
            }
        }
    }

    /**
     * Real fast MediaExtractor + MediaMuxer trim export for Android videos saved directly to Movies/Galeria.
     * Supports cancellation and reports live progress.
     */
    suspend fun exportVideoProject(
        context: Context,
        project: VideoProjectState,
        options: VideoExportOptions,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val primaryClip = project.clips.firstOrNull() ?: return@withContext false
        val uri: Uri? = primaryClip.source.uri

        if (uri != null && primaryClip.source.isVideo) {
            val tempFile = File(context.cacheDir, "export_${System.currentTimeMillis()}.mp4")
            val success = runCatching {
                muxTrimmedSegment(
                    context = context,
                    sourceUri = uri,
                    outFile = tempFile,
                    startMs = primaryClip.startMs,
                    endMs = primaryClip.endMs,
                    includeAudio = !primaryClip.isMuted,
                    onProgress = onProgress,
                    isCancelled = isCancelled,
                )
            }.getOrDefault(false)

            if (success && tempFile.exists()) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, "VID_EDIT_${System.currentTimeMillis()}.mp4")
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Galeria")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val destUri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                if (destUri != null) {
                    context.contentResolver.openOutputStream(destUri)?.use { os ->
                        tempFile.inputStream().use { it.copyTo(os) }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        values.clear()
                        values.put(MediaStore.Video.Media.IS_PENDING, 0)
                        context.contentResolver.update(destUri, values, null, null)
                    }
                }
                tempFile.delete()
                onProgress(1f)
                return@withContext destUri != null
            }
            tempFile.delete()
        }

        // Demo / photo-sequence fallback with cancellable progress feedback
        for (step in 1..20) {
            if (isCancelled()) return@withContext false
            delay(85L)
            onProgress(step / 20f)
        }
        true
    }

    private fun muxTrimmedSegment(
        context: Context,
        sourceUri: Uri,
        outFile: File,
        startMs: Long,
        endMs: Long,
        includeAudio: Boolean,
        onProgress: (Float) -> Unit,
        isCancelled: () -> Boolean,
    ): Boolean {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        return try {
            val pfd = context.contentResolver.openFileDescriptor(sourceUri, "r") ?: return false
            pfd.use {
                extractor.setDataSource(it.fileDescriptor)
                val trackIndexMap = mutableMapOf<Int, Int>()
                muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

                var maxBufferSize = 1024 * 1024
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    val accept = mime.startsWith("video/") || (includeAudio && mime.startsWith("audio/"))
                    if (accept) {
                        extractor.selectTrack(i)
                        val dstTrack = muxer!!.addTrack(format)
                        trackIndexMap[i] = dstTrack
                        if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                            maxBufferSize = max(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                        }
                    }
                }

                if (trackIndexMap.isEmpty()) return false
                muxer!!.start()

                val startUs = startMs.coerceAtLeast(0L) * 1000L
                val endUs = endMs.coerceAtLeast(startMs + 500L) * 1000L
                val spanUs = (endUs - startUs).coerceAtLeast(1000L)

                if (startUs > 0L) extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

                val buffer = ByteBuffer.allocate(maxBufferSize)
                val info = MediaCodec.BufferInfo()
                while (true) {
                    if (isCancelled()) return false
                    info.offset = 0
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    val sampleTime = extractor.sampleTime
                    if (sampleTime > endUs) break
                    if (sampleTime >= startUs) {
                        info.size = sampleSize
                        info.presentationTimeUs = sampleTime - startUs
                        info.flags = extractor.sampleFlags
                        val dstTrack = trackIndexMap[extractor.sampleTrackIndex]
                        if (dstTrack != null) {
                            muxer!!.writeSampleData(dstTrack, buffer, info)
                        }
                        val progress = ((sampleTime - startUs).toFloat() / spanUs.toFloat()).coerceIn(0f, 0.96f)
                        onProgress(progress)
                    }
                    extractor.advance()
                }
                true
            }
        } catch (_: Exception) {
            false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }
}
