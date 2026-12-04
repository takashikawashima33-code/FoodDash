package com.fooddash.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.fooddash.app.model.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "FoodDashPrinter"
private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

class BluetoothPrinterHelper(private val context: Context) {

    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        manager?.adapter ?: BluetoothAdapter.getDefaultAdapter()
    }

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled == true

    fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): List<BluetoothDevice> {
        if (!hasBluetoothPermissions() || !isBluetoothEnabled()) return emptyList()
        val pairedDevices = bluetoothAdapter?.bondedDevices ?: return emptyList()
        return pairedDevices.filter { device ->
            val name = device.name.orEmpty().lowercase(Locale.ROOT)
            name.contains("pt210") || name.contains("pt-210") || name.contains("printer") ||
                    name.contains("innerprinter") || name.contains("pos") || name.contains("58")
        }.ifEmpty { pairedDevices.toList() }
    }

    @SuppressLint("MissingPermission")
    suspend fun printOrderReceipt(
        order: Order,
        targetDevice: BluetoothDevice? = null,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val mainHandler = Handler(Looper.getMainLooper())
        fun postStatus(msg: String) {
            mainHandler.post {
                try {
                    onStatusUpdate(msg)
                } catch (_: Exception) {}
            }
        }

        try {
            if (!hasBluetoothPermissions()) {
                return@withContext Result.failure(SecurityException("Bluetooth permission required. Please enable Bluetooth permission in Settings."))
            }
            if (!isBluetoothEnabled()) {
                return@withContext Result.failure(IllegalStateException("Bluetooth is turned off. Please turn on Bluetooth to connect your Officom PT210 printer."))
            }

            val deviceToConnect = targetDevice ?: getPairedPrinters().firstOrNull { dev ->
                val name = dev.name.orEmpty().lowercase(Locale.ROOT)
                name.contains("pt210") || name.contains("pt-210")
            } ?: getPairedPrinters().firstOrNull()

            if (deviceToConnect == null) {
                return@withContext Result.failure(IllegalStateException("No paired Bluetooth printer found. Please pair your Officom PT210 printer in Phone Bluetooth Settings first."))
            }

            val deviceName = deviceToConnect.name.orEmpty().ifBlank { "Officom PT210" }
            postStatus("Connecting to $deviceName...")

            bluetoothAdapter?.cancelDiscovery()

            val socket: BluetoothSocket = try {
                val s = deviceToConnect.createRfcommSocketToServiceRecord(SPP_UUID)
                s.connect()
                s
            } catch (e: Exception) {
                Log.w(TAG, "Standard SPP connection failed (${e.message}), trying channel 1 reflection fallback")
                val m = deviceToConnect.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                val fallbackSocket = m.invoke(deviceToConnect, 1) as BluetoothSocket
                fallbackSocket.connect()
                fallbackSocket
            }

            val outputStream: OutputStream = socket.outputStream

            postStatus("Printing receipt...")

            val receiptBytes = buildReceiptBytes(order)
            outputStream.write(receiptBytes)
            outputStream.flush()

            delay(500)
            socket.close()

            postStatus("Receipt printed on $deviceName!")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Printer error: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun buildReceiptBytes(order: Order): ByteArray {
        val baos = ByteArrayOutputStream()

        fun write(bytes: ByteArray) = baos.write(bytes)
        fun writeText(text: String) = baos.write(text.toByteArray(Charsets.US_ASCII))

        val escInit = byteArrayOf(0x1B, 0x40)
        val alignCenter = byteArrayOf(0x1B, 0x61, 0x01)
        val alignLeft = byteArrayOf(0x1B, 0x61, 0x00)
        val boldOn = byteArrayOf(0x1B, 0x45, 0x01)
        val boldOff = byteArrayOf(0x1B, 0x45, 0x00)
        val doubleSize = byteArrayOf(0x1D, 0x21, 0x11)
        val normalSize = byteArrayOf(0x1D, 0x21, 0x00)
        val divider = "--------------------------------\n"

        write(escInit)

        // HEADER
        write(alignCenter)
        write(boldOn)
        write(doubleSize)
        writeText("FoodDash\n")
        write(normalSize)
        writeText("Campus Kitchen\n")
        write(boldOff)
        writeText("Main Student Center\n")
        writeText(divider)

        // ORDER INFO
        write(alignLeft)
        val displayId = if (order.id.startsWith("ORD-", ignoreCase = true)) {
            "#${order.id.uppercase()}"
        } else if (order.id.length >= 6) {
            "#ORD-${order.id.takeLast(6).uppercase()}"
        } else {
            "#${order.id.uppercase()}"
        }

        val dateFormatted = try {
            SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()).format(Date(order.createdAtMillis))
        } catch (_: Exception) { "N/A" }

        writeText("Order ID : $displayId\n")
        writeText("Date     : $dateFormatted\n")
        if (order.customerName.isNotBlank()) {
            writeText("Customer : ${order.customerName}\n")
        }
        writeText("Payment  : ${order.paymentMethod} (${order.paymentStatus})\n")
        writeText(divider)

        // ITEMS TABLE
        write(boldOn)
        writeText(formatTwoColumns("QTY ITEM", "PRICE"))
        writeText("\n")
        write(boldOff)
        writeText(divider)

        val itemsToPrint = order.displayItems
        if (itemsToPrint.isNotEmpty()) {
            for (item in itemsToPrint) {
                val qtyStr = "${item.quantity}x "
                val priceStr = "P${String.format(Locale.US, "%.2f", item.price * item.quantity)}"
                val itemName = item.name

                writeText(formatTwoColumns("$qtyStr$itemName", priceStr))
                writeText("\n")

                if (item.specialRequest.isNotBlank()) {
                    writeText("   Note: ${item.specialRequest}\n")
                }
            }
        } else {
            writeText("Order Item\n")
        }

        writeText(divider)

        // TOTALS
        write(boldOn)
        writeText(formatTwoColumns("TOTAL PAID:", "P${String.format(Locale.US, "%.2f", order.total)}"))
        writeText("\n")
        write(boldOff)
        writeText(divider)

        // FOOTER
        write(alignCenter)
        writeText("Estimated Pickup: ${order.pickupTimeLabel.ifBlank { "15 mins" }}\n\n")
        write(boldOn)
        writeText("Thank you for ordering!\n")
        writeText("Please present this receipt\n")
        writeText("upon pickup.\n")
        write(boldOff)
        writeText("\n\n\n\n")

        return baos.toByteArray()
    }

    private fun formatTwoColumns(left: String, right: String, totalWidth: Int = 32): String {
        val maxLeftLen = totalWidth - right.length - 1
        val truncatedLeft = if (left.length > maxLeftLen) left.take(maxLeftLen) else left
        val spaceCount = (totalWidth - truncatedLeft.length - right.length).coerceAtLeast(1)
        return truncatedLeft + " ".repeat(spaceCount) + right
    }
}