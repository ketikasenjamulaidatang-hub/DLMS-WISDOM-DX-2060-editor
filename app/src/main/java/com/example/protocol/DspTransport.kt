package com.example.protocol

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

const val ACTION_USB_PERMISSION = "com.aistudio.wisdomdsp.kqmxrz.USB_PERMISSION"

interface DspTransport {
    val incomingFrames: Flow<ByteArray>
    val rawIncomingChunks: Flow<ByteArray>
    val isConnected: Boolean
    val endpointLabel: String
    suspend fun send(packet: ByteArray): Boolean
    fun disconnect()
}

/**
 * Real LAN / TCP-IP transport for Wisdom DX-2060 / DX-2069 or RS232-to-Ethernet bridges.
 */
class TcpDspTransport(
    private val host: String,
    private val port: Int,
    private val connectTimeoutMs: Int = 2500
) : DspTransport {
    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    private val parser = WisdomProtocol.FrameParser()
    private val _incomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<ByteArray> = _incomingFrames.asSharedFlow()
    private val _rawIncomingChunks = MutableSharedFlow<ByteArray>(extraBufferCapacity = 128)
    override val rawIncomingChunks: Flow<ByteArray> = _rawIncomingChunks.asSharedFlow()

    @Volatile
    override var isConnected: Boolean = false
        private set

    override val endpointLabel: String
        get() = "$host:$port"

    suspend fun connect(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val s = Socket()
            s.tcpNoDelay = true
            s.connect(InetSocketAddress(host, port), connectTimeoutMs)
            s.soTimeout = 500
            socket = s
            input = s.getInputStream()
            output = s.getOutputStream()
            isConnected = true
            parser.reset()
        }.onFailure {
            disconnect()
        }
    }

    suspend fun readLoop() = withContext(Dispatchers.IO) {
        val buf = ByteArray(256)
        while (isConnected) {
            try {
                val stream = input ?: break
                val count = stream.read(buf)
                if (count > 0) {
                    val rawSlice = buf.copyOfRange(0, count)
                    _rawIncomingChunks.tryEmit(rawSlice)
                    val frames = parser.feed(buf, count)
                    frames.forEach { _incomingFrames.tryEmit(it) }
                } else if (count == -1) {
                    break
                }
            } catch (_: java.net.SocketTimeoutException) {
                // Keep looping cleanly
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                break
            }
        }
        isConnected = false
    }

    override suspend fun send(packet: ByteArray): Boolean = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext false
        try {
            val out = output ?: return@withContext false
            out.write(packet)
            out.flush()
            true
        } catch (_: Exception) {
            isConnected = false
            false
        }
    }

    override fun disconnect() {
        isConnected = false
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }
}

/**
 * Pure Android UsbManager RS232 USB-Serial driver (115200 8N1) supporting:
 * - CH340 / CH341 (0x1A86)
 * - CP210x (0x10C4)
 * - FTDI FT232R/FT231X (0x0403)
 * - Prolific PL2303 (0x067B)
 * - Standard CDC-ACM
 */
class UsbSerialDspTransport(private val context: Context) : DspTransport {
    private val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
    private var connection: UsbDeviceConnection? = null
    private var claimedInterface: UsbInterface? = null
    private var readEndpoint: UsbEndpoint? = null
    private var writeEndpoint: UsbEndpoint? = null
    private var activeDeviceName: String = ""
    private val parser = WisdomProtocol.FrameParser()

    private val _incomingFrames = MutableSharedFlow<ByteArray>(extraBufferCapacity = 64)
    override val incomingFrames: Flow<ByteArray> = _incomingFrames.asSharedFlow()
    private val _rawIncomingChunks = MutableSharedFlow<ByteArray>(extraBufferCapacity = 128)
    override val rawIncomingChunks: Flow<ByteArray> = _rawIncomingChunks.asSharedFlow()

    @Volatile
    override var isConnected: Boolean = false
        private set

    override val endpointLabel: String
        get() = activeDeviceName.ifBlank { "USB RS232" }

    fun listCompatibleDevices(): List<UsbDevice> {
        return usbManager.deviceList.values.filter { isSupportedSerialDevice(it) }
    }

    fun formatDeviceLabel(device: UsbDevice): String {
        val chip = when (device.vendorId) {
            0x1A86 -> "CH340/341"
            0x10C4 -> "CP210x"
            0x0403 -> "FTDI"
            0x067B -> "PL2303"
            else -> "CDC-ACM"
        }
        val prod = device.productName?.takeIf { it.isNotBlank() } ?: chip
        return "$prod (VID:%04X PID:%04X)".format(device.vendorId, device.productId)
    }

    fun hasPermission(device: UsbDevice): Boolean = usbManager.hasPermission(device)

    fun requestPermission(device: UsbDevice) {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val intent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val pi = PendingIntent.getBroadcast(context, 0, intent, flags)
        usbManager.requestPermission(device, pi)
    }

    suspend fun connect(device: UsbDevice, baudRate: Int = WisdomProtocol.BAUD_RATE): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                disconnect()
                val conn = usbManager.openDevice(device)
                    ?: throw IllegalStateException("Cannot open USB device (permission denied?)")
                var selectedIface: UsbInterface? = null
                var inEp: UsbEndpoint? = null
                var outEp: UsbEndpoint? = null

                for (i in 0 until device.interfaceCount) {
                    val iface = device.getInterface(i)
                    var foundIn: UsbEndpoint? = null
                    var foundOut: UsbEndpoint? = null
                    for (j in 0 until iface.endpointCount) {
                        val ep = iface.getEndpoint(j)
                        if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                            if (ep.direction == UsbConstants.USB_DIR_IN) foundIn = ep
                            else if (ep.direction == UsbConstants.USB_DIR_OUT) foundOut = ep
                        }
                    }
                    if (foundIn != null && foundOut != null) {
                        selectedIface = iface
                        inEp = foundIn
                        outEp = foundOut
                        break
                    }
                }

                if (selectedIface == null || inEp == null || outEp == null) {
                    conn.close()
                    throw IllegalStateException("No bulk serial endpoints found")
                }
                if (!conn.claimInterface(selectedIface, true)) {
                    conn.close()
                    throw IllegalStateException("Failed to claim USB interface")
                }

                configureSerialChip(conn, device.vendorId, selectedIface.id, baudRate)

                connection = conn
                claimedInterface = selectedIface
                readEndpoint = inEp
                writeEndpoint = outEp
                activeDeviceName = formatDeviceLabel(device)
                isConnected = true
                parser.reset()
            }.onFailure {
                disconnect()
            }
        }

    private fun configureSerialChip(conn: UsbDeviceConnection, vid: Int, ifaceId: Int, baud: Int) {
        when (vid) {
            0x1A86 -> {
                // CH340/CH341 init for selectable baud 8N1 (Linux ch341.c divisors)
                val ch340Value = when (baud) {
                    115200 -> 0xCC03
                    57600 -> 0x9803
                    38400 -> 0x6403
                    19200 -> 0xD902
                    9600 -> 0xB202
                    else -> 0xCC03
                }
                conn.controlTransfer(0x40, 0xA1, 0, 0, null, 0, 500)
                conn.controlTransfer(0x40, 0x9A, 0x1312, ch340Value, null, 0, 500)
                conn.controlTransfer(0x40, 0x9A, 0x0F2C, 0x0008, null, 0, 500)
                conn.controlTransfer(0x40, 0x9A, 0x1312, ch340Value, null, 0, 500)
                conn.controlTransfer(0x40, 0x9A, 0x2518, 0x00C3, null, 0, 500)
                conn.controlTransfer(0x40, 0xA4, 0xFF, 0, null, 0, 500)
            }
            0x10C4 -> {
                // CP210x enable UART + selectable baud 8N1
                conn.controlTransfer(0x41, 0x00, 0x0001, ifaceId, null, 0, 500)
                val baudBytes = byteArrayOf(
                    (baud and 0xFF).toByte(),
                    ((baud shr 8) and 0xFF).toByte(),
                    ((baud shr 16) and 0xFF).toByte(),
                    ((baud shr 24) and 0xFF).toByte()
                )
                conn.controlTransfer(0x41, 0x1E, 0, ifaceId, baudBytes, 4, 500)
                conn.controlTransfer(0x41, 0x03, 0x0800, ifaceId, null, 0, 500)
            }
            0x0403 -> {
                // FTDI reset + selectable baud divisor + 8N1
                val ftdiDiv = when (baud) {
                    115200 -> 0x001A
                    57600 -> 0x0034
                    38400 -> 0x004E
                    19200 -> 0x009C
                    9600 -> 0x0138
                    else -> 0x001A
                }
                conn.controlTransfer(0x40, 0x00, 0x0000, 0, null, 0, 500)
                conn.controlTransfer(0x40, 0x03, ftdiDiv, 0, null, 0, 500)
                conn.controlTransfer(0x40, 0x04, 0x0008, 0, null, 0, 500)
            }
            else -> {
                // Standard CDC-ACM SET_LINE_CODING (115200, 1 stop, no parity, 8 data bits)
                val coding = byteArrayOf(
                    (baud and 0xFF).toByte(),
                    ((baud shr 8) and 0xFF).toByte(),
                    ((baud shr 16) and 0xFF).toByte(),
                    ((baud shr 24) and 0xFF).toByte(),
                    0x00, // 1 stop bit
                    0x00, // no parity
                    0x08  // 8 data bits
                )
                conn.controlTransfer(0x21, 0x20, 0, ifaceId, coding, coding.size, 500)
                conn.controlTransfer(0x21, 0x22, 0x03, ifaceId, null, 0, 500)
            }
        }
    }

    suspend fun readLoop() = withContext(Dispatchers.IO) {
        val buf = ByteArray(128)
        while (isConnected) {
            val conn = connection ?: break
            val ep = readEndpoint ?: break
            val len = conn.bulkTransfer(ep, buf, buf.size, 250)
            if (len > 0) {
                val startOffset = if (activeDeviceName.contains("FTDI") && len >= 2) 2 else 0
                if (len > startOffset) {
                    val slice = buf.copyOfRange(startOffset, len)
                    _rawIncomingChunks.tryEmit(slice)
                    val frames = parser.feed(slice, slice.size)
                    frames.forEach { _incomingFrames.tryEmit(it) }
                }
            }
        }
    }

    override suspend fun send(packet: ByteArray): Boolean = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext false
        val conn = connection ?: return@withContext false
        val ep = writeEndpoint ?: return@withContext false
        val sent = conn.bulkTransfer(ep, packet, packet.size, 400)
        sent == packet.size
    }

    override fun disconnect() {
        isConnected = false
        claimedInterface?.let { iface ->
            runCatching { connection?.releaseInterface(iface) }
        }
        runCatching { connection?.close() }
        connection = null
        claimedInterface = null
        readEndpoint = null
        writeEndpoint = null
        activeDeviceName = ""
    }

    private fun isSupportedSerialDevice(device: UsbDevice): Boolean {
        val knownVids = setOf(0x1A86, 0x10C4, 0x0403, 0x067B)
        if (device.vendorId in knownVids) return true
        for (i in 0 until device.interfaceCount) {
            val iface = device.getInterface(i)
            if (iface.interfaceClass == UsbConstants.USB_CLASS_COMM ||
                iface.interfaceClass == UsbConstants.USB_CLASS_CDC_DATA
            ) {
                return true
            }
        }
        return false
    }
}
