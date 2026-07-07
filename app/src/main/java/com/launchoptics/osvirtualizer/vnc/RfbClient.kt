package com.launchoptics.osvirtualizer.vnc

import android.graphics.Bitmap
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

private const val TAG = "RfbClient"

/**
 * A minimal RFB (VNC) protocol 3.8 client, connecting over a Unix-domain
 * socket to QEMU's built-in VNC server (`-vnc unix:<path>`).
 *
 * QEMU's VNC server is the standard, portable way to get a guest framebuffer
 * out of a qemu-system-* process without linking SDL/GL into the native
 * binary or writing a custom JNI display bridge — the tradeoff is one extra
 * (local, in-process-to-in-process, no TCP) hop for frame + input data,
 * which is negligible next to actual guest CPU execution time.
 *
 * Supports: no-auth and VNC-auth (DES) security types, the mandatory Raw
 * encoding plus CopyRect, and pointer/keyboard input events. This is enough
 * to drive a real desktop session; it is intentionally not a full-featured
 * VNC client (no Tight/ZRLE compression, no clipboard, no file transfer).
 */
class RfbClient(private val socketPath: String, private val password: String? = null) {

    data class FrameSize(val width: Int, val height: Int)

    private var socket: LocalSocket? = null
    private var input: DataInputStream? = null
    private var output: DataOutputStream? = null

    private val _frame = MutableStateFlow<Bitmap?>(null)
    val frame: StateFlow<Bitmap?> = _frame.asStateFlow()

    private val _frameSize = MutableStateFlow<FrameSize?>(null)
    val frameSize: StateFlow<FrameSize?> = _frameSize.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    @Volatile private var running = false
    private lateinit var bitmap: Bitmap
    private var bytesPerPixel = 4

    /** Connects, performs the RFB handshake, and blocks pumping framebuffer updates until [disconnect]. */
    fun run() {
        try {
            connectSocket()
            handshake()
            running = true
            _connected.value = true
            requestFullUpdate(incremental = false)
            pumpServerMessages()
        } catch (e: IOException) {
            Log.w(TAG, "RFB session ended: ${e.message}")
        } finally {
            _connected.value = false
            closeQuietly()
        }
    }

    fun disconnect() {
        running = false
        closeQuietly()
    }

    private fun connectSocket() {
        val s = LocalSocket()
        s.connect(LocalSocketAddress(socketPath, LocalSocketAddress.Namespace.FILESYSTEM))
        socket = s
        input = DataInputStream(s.inputStream.buffered())
        output = DataOutputStream(s.outputStream.buffered())
    }

    private fun handshake() {
        val inp = input!!
        val out = output!!

        val serverVersion = ByteArray(12).also { inp.readFully(it) }
        Log.i(TAG, "Server protocol version: ${String(serverVersion).trim()}")
        out.write("RFB 003.008\n".toByteArray())
        out.flush()

        val numTypes = inp.readUnsignedByte()
        if (numTypes == 0) {
            val reason = readRfbString(inp)
            throw IOException("Server refused connection: $reason")
        }
        val types = ByteArray(numTypes).also { inp.readFully(it) }

        val chosen = when {
            types.contains(1.toByte()) -> 1 // None
            types.contains(2.toByte()) -> 2 // VNC auth (DES)
            else -> throw IOException("No supported security type among ${types.toList()}")
        }
        out.writeByte(chosen)
        out.flush()

        if (chosen == 2) {
            val challenge = ByteArray(16).also { inp.readFully(it) }
            out.write(desEncryptChallenge(challenge, password.orEmpty()))
            out.flush()
        }

        val securityResult = inp.readInt()
        if (securityResult != 0) {
            val reason = if (inp.available() > 0) readRfbString(inp) else "authentication failed"
            throw IOException("Security handshake failed: $reason")
        }

        out.writeByte(1) // ClientInit: shared session
        out.flush()

        val width = inp.readUnsignedShort()
        val height = inp.readUnsignedShort()
        // PIXEL_FORMAT (16 bytes) + name length + name; we don't need the
        // server's native format because we always request our own below.
        val serverPixelFormat = ByteArray(16).also { inp.readFully(it) }
        val nameLength = inp.readInt()
        val name = ByteArray(nameLength).also { inp.readFully(it) }
        Log.i(TAG, "Desktop '${String(name)}' is ${width}x$height (server native format read, requesting 32bpp)")

        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        _frameSize.value = FrameSize(width, height)
        _frame.value = bitmap

        setPixelFormat32Bpp()
        setEncodings()
    }

    private fun setPixelFormat32Bpp() {
        val out = output!!
        out.writeByte(0) // message-type: SetPixelFormat
        out.write(ByteArray(3)) // padding
        // bits-per-pixel, depth, big-endian-flag, true-color-flag
        out.writeByte(32)
        out.writeByte(24)
        out.writeByte(0)
        out.writeByte(1)
        // red/green/blue max (16-bit each) + shifts, little-endian RGBA8888 layout
        out.writeShort(255); out.writeShort(255); out.writeShort(255)
        out.writeByte(16); out.writeByte(8); out.writeByte(0)
        out.write(ByteArray(3)) // padding
        out.flush()
        bytesPerPixel = 4
    }

    private fun setEncodings() {
        val out = output!!
        val encodings = intArrayOf(0, 1) // Raw, CopyRect
        out.writeByte(2) // message-type: SetEncodings
        out.writeByte(0) // padding
        out.writeShort(encodings.size)
        encodings.forEach { out.writeInt(it) }
        out.flush()
    }

    private fun requestFullUpdate(incremental: Boolean) {
        val size = _frameSize.value ?: return
        val out = output!!
        out.writeByte(3) // FramebufferUpdateRequest
        out.writeByte(if (incremental) 1 else 0)
        out.writeShort(0); out.writeShort(0)
        out.writeShort(size.width); out.writeShort(size.height)
        out.flush()
    }

    private fun pumpServerMessages() {
        val inp = input!!
        while (running) {
            val messageType = try {
                inp.readUnsignedByte()
            } catch (e: EOFException) {
                break
            }
            when (messageType) {
                0 -> handleFramebufferUpdate(inp)
                2 -> { /* Bell */ }
                3 -> { // ServerCutText
                    inp.skipBytes(3)
                    val len = inp.readInt()
                    inp.skipBytes(len)
                }
                else -> Log.w(TAG, "Unknown server message type $messageType")
            }
        }
    }

    private fun handleFramebufferUpdate(inp: DataInputStream) {
        inp.readByte() // padding
        val numRects = inp.readUnsignedShort()
        var dirty = false
        repeat(numRects) {
            val x = inp.readUnsignedShort()
            val y = inp.readUnsignedShort()
            val w = inp.readUnsignedShort()
            val h = inp.readUnsignedShort()
            val encoding = inp.readInt()
            when (encoding) {
                0 -> { // Raw
                    val rowBytes = w * bytesPerPixel
                    val buf = ByteArray(rowBytes)
                    val pixels = IntArray(w)
                    for (row in 0 until h) {
                        inp.readFully(buf)
                        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
                        for (col in 0 until w) pixels[col] = bb.int
                        bitmap.setPixels(pixels, 0, w, x, y + row, w, 1)
                    }
                    dirty = true
                }
                1 -> { // CopyRect
                    val srcX = inp.readUnsignedShort()
                    val srcY = inp.readUnsignedShort()
                    val row = IntArray(w)
                    // Simple (non-overlap-safe) row-by-row copy; adequate for
                    // the typical non-overlapping scroll/move rects QEMU sends.
                    for (r in 0 until h) {
                        bitmap.getPixels(row, 0, w, srcX, srcY + r, w, 1)
                        bitmap.setPixels(row, 0, w, x, y + r, w, 1)
                    }
                    dirty = true
                }
                else -> throw IOException("Unsupported encoding $encoding (only Raw/CopyRect are implemented)")
            }
        }
        if (dirty) _frame.value = bitmap
        requestFullUpdate(incremental = true)
    }

    fun sendPointerEvent(x: Int, y: Int, buttonMask: Int) {
        val out = output ?: return
        try {
            synchronized(out) {
                out.writeByte(5)
                out.writeByte(buttonMask)
                out.writeShort(x)
                out.writeShort(y)
                out.flush()
            }
        } catch (e: IOException) {
            Log.w(TAG, "sendPointerEvent failed: ${e.message}")
        }
    }

    fun sendKeyEvent(keysym: Int, down: Boolean) {
        val out = output ?: return
        try {
            synchronized(out) {
                out.writeByte(4)
                out.writeByte(if (down) 1 else 0)
                out.writeShort(0)
                out.writeInt(keysym)
                out.flush()
            }
        } catch (e: IOException) {
            Log.w(TAG, "sendKeyEvent failed: ${e.message}")
        }
    }

    private fun readRfbString(inp: DataInputStream): String {
        val len = inp.readInt()
        val bytes = ByteArray(len)
        inp.readFully(bytes)
        return String(bytes)
    }

    private fun closeQuietly() {
        try { socket?.close() } catch (_: IOException) { }
        socket = null
        input = null
        output = null
    }

    /** RFB's DES challenge-response: an 8-byte password, bit-reversed per byte, used as a DES key. */
    private fun desEncryptChallenge(challenge: ByteArray, password: String): ByteArray {
        val keyBytes = ByteArray(8)
        val pwBytes = password.toByteArray(Charsets.US_ASCII)
        for (i in 0 until 8) {
            val b = if (i < pwBytes.size) pwBytes[i] else 0
            keyBytes[i] = reverseBits(b)
        }
        val cipher = Cipher.getInstance("DES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "DES"))
        return cipher.doFinal(challenge)
    }

    private fun reverseBits(b: Byte): Byte {
        var v = b.toInt() and 0xFF
        var r = 0
        for (i in 0 until 8) {
            r = (r shl 1) or (v and 1)
            v = v shr 1
        }
        return r.toByte()
    }

    companion object {
        /** Cheap availability probe so callers can distinguish "no digest support" during tests. */
        fun md5(bytes: ByteArray): ByteArray = MessageDigest.getInstance("MD5").digest(bytes)
    }
}
