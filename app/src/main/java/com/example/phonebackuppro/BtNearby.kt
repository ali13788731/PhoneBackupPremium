package com.example.phonebackuppro

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat

/** Live list of the phones around (paired ones first), filled by the Bluetooth discovery; drawn as blips on the radar. */
object BtNearby {
    data class Dev(val name: String, val address: String, val paired: Boolean)

    val devices = mutableStateListOf<Dev>()
    var scanning by mutableStateOf(false); private set
    private var receiver: BroadcastReceiver? = null

    @SuppressLint("MissingPermission")
    private fun add(d: BluetoothDevice) {
        val name = runCatching { d.name }.getOrNull().orEmpty().ifBlank { d.address }
        val paired = d.bondState == BluetoothDevice.BOND_BONDED
        val i = devices.indexOfFirst { it.address == d.address }
        val dev = Dev(name, d.address, paired)
        if (i >= 0) devices[i] = dev else devices.add(dev)
        devices.sortByDescending { it.paired }
    }

    @SuppressLint("MissingPermission")
    fun start(ctx: Context) {
        stop(ctx)
        val ad = P2P.btAdapter(ctx) ?: return
        if (!P2P.btReady(ctx)) return
        devices.clear()
        runCatching { ad.bondedDevices.forEach { add(it) } }
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                when (i.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val d = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        else @Suppress("DEPRECATION") i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                        if (d != null) add(d)
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> scanning = false
                }
            }
        }
        receiver = r
        val f = IntentFilter().apply { addAction(BluetoothDevice.ACTION_FOUND); addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED) }
        ContextCompat.registerReceiver(ctx.applicationContext, r, f, ContextCompat.RECEIVER_EXPORTED)
        scanning = runCatching { ad.startDiscovery() }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    /** Keeps the radar alive: a Bluetooth scan lasts ~12 s, so a new one starts when it ended (found phones stay on the radar). */
    @SuppressLint("MissingPermission")
    fun rescan(ctx: Context) {
        if (scanning || receiver == null) return
        val ad = P2P.btAdapter(ctx) ?: return
        scanning = runCatching { ad.startDiscovery() }.getOrDefault(false)
    }

    fun stop(ctx: Context) {
        receiver?.let { runCatching { ctx.applicationContext.unregisterReceiver(it) } }
        receiver = null
        if (P2P.btGranted(ctx)) runCatching { P2P.btAdapter(ctx)?.cancelDiscovery() }
        scanning = false
    }
}
