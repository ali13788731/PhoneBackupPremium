package com.example.phonebackuppro

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.lang.AutoCloseable

@Suppress("DEPRECATION")
object ReceiverRadar {
    private const val TYPE = "_pbp-receiver._tcp."
    data class Receiver(val name: String, val address: String, val port: Int)

    fun advertise(context: Context, port: Int): AutoCloseable? {
        val manager = context.getSystemService(NsdManager::class.java) ?: return null
        val listener = object : NsdManager.RegistrationListener {
            override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) = Unit
            override fun onServiceRegistered(info: NsdServiceInfo) = Unit
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
        }
        val service = NsdServiceInfo().apply {
            serviceName = "Phone Backup · ${Build.MODEL.take(24)}"
            serviceType = TYPE
            setPort(port)
        }
        return runCatching {
            manager.registerService(service, NsdManager.PROTOCOL_DNS_SD, listener)
            AutoCloseable { runCatching { manager.unregisterService(listener) } }
        }.getOrNull()
    }

    fun discover(context: Context, publish: (List<Receiver>) -> Unit): AutoCloseable? {
        val manager = context.getSystemService(NsdManager::class.java) ?: return null
        val main = Handler(Looper.getMainLooper())
        val found = linkedMapOf<String, Receiver>()
        val pending = linkedMapOf<String, NsdServiceInfo>()
        val visible = mutableSetOf<String>()
        var closed = false
        var resolving = false
        fun emit() = publish(found.values.toList())
        fun resolveNext() {
            if (closed || resolving) return
            val info = pending.values.firstOrNull() ?: return
            val name = info.serviceName
            pending.remove(name)
            resolving = true
            val resolver = object : NsdManager.ResolveListener {
                override fun onResolveFailed(service: NsdServiceInfo, error: Int) { main.post { resolving = false; resolveNext() } }
                override fun onServiceResolved(service: NsdServiceInfo) {
                    main.post {
                        if (!closed && name in visible) {
                            val address = service.host?.hostAddress
                            if (address != null && service.host?.isSiteLocalAddress == true && !address.contains(':')) {
                                found[name] = Receiver(name.substringAfter("· ", name), address, service.port)
                                emit()
                            }
                        }
                        resolving = false
                        resolveNext()
                    }
                }
            }
            runCatching { manager.resolveService(info, resolver) }.onFailure { resolving = false; resolveNext() }
        }
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onStartDiscoveryFailed(type: String, error: Int) = Unit
            override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onServiceFound(info: NsdServiceInfo) {
                main.post {
                    if (!closed && visible.add(info.serviceName)) {
                        pending[info.serviceName] = info
                        resolveNext()
                    }
                }
            }
            override fun onServiceLost(info: NsdServiceInfo) {
                main.post {
                    if (!closed) {
                        visible.remove(info.serviceName)
                        pending.remove(info.serviceName)
                        if (found.remove(info.serviceName) != null) emit()
                    }
                }
            }
        }
        return runCatching {
            manager.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            AutoCloseable { closed = true; runCatching { manager.stopServiceDiscovery(listener) } }
        }.getOrNull()
    }
}
