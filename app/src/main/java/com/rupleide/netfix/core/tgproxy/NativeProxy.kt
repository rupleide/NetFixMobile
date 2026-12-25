package com.rupleide.netfix.core.tgproxy

import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer

interface ProxyLibrary : Library {
    companion object {
        val INSTANCE = Native.load("tgwsproxy", ProxyLibrary::class.java) as ProxyLibrary
    }

    fun StartProxy(host: String, port: Int, dcIps: String, secret: String, verbose: Int): Int
    fun StopProxy(): Int
    fun SetPoolSize(size: Int)
    fun FlushPools()
    fun SetPowerSave(enabled: Int)
    fun SetCfProxyCacheDir(cacheDir: String)
    fun SetCfProxyConfig(enabled: Int, priority: Int, userDomain: String)
    fun SetCfFrontIps(ips: String)
    fun ForgetCfFront()
    fun SetCfPlainFirst(enabled: Int)
    fun SetDirectFastFail(enabled: Int)
    fun SetTgCfFirst(enabled: Int)
    fun SetTgCfFailover(enabled: Int)
    fun SetTgEarlyRetry(enabled: Int)
    fun SetTgFasterFallback(enabled: Int)
    fun GetSecretWithPrefix(): Pointer?
    fun GetStats(): Pointer?
    fun TakeLogs(): Pointer?
    fun FreeString(p: Pointer)
}

object NativeProxy {
    fun startProxy(host: String, port: Int, dcIps: String, secret: String, verbose: Int): Int {
        return ProxyLibrary.INSTANCE.StartProxy(host, port, dcIps, secret, verbose)
    }

    fun stopProxy(): Int {
        return ProxyLibrary.INSTANCE.StopProxy()
    }

    fun flushPools() {
        try {
            ProxyLibrary.INSTANCE.FlushPools()
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setPowerSave(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetPowerSave(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setPoolSize(size: Int) {
        ProxyLibrary.INSTANCE.SetPoolSize(size)
    }

    fun setCfProxyCacheDir(cacheDir: String) {
        ProxyLibrary.INSTANCE.SetCfProxyCacheDir(cacheDir)
    }

    fun setCfProxyConfig(enabled: Boolean, priority: Boolean, userDomain: String) {
        ProxyLibrary.INSTANCE.SetCfProxyConfig(
            if (enabled) 1 else 0,
            if (priority) 1 else 0,
            userDomain
        )
    }

    fun setCfFrontIps(ips: List<String>) {
        try {
            ProxyLibrary.INSTANCE.SetCfFrontIps(ips.joinToString(","))
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setCfPlainFirst(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetCfPlainFirst(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setDirectFastFail(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetDirectFastFail(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setTgCfFirst(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetTgCfFirst(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setTgCfFailover(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetTgCfFailover(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setTgEarlyRetry(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetTgEarlyRetry(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun setTgFasterFallback(enabled: Boolean) {
        try {
            ProxyLibrary.INSTANCE.SetTgFasterFallback(if (enabled) 1 else 0)
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun forgetCfFront() {
        try {
            ProxyLibrary.INSTANCE.ForgetCfFront()
        } catch (_: UnsatisfiedLinkError) {
        }
    }

    fun getSecretWithPrefix(): String? {
        val ptr = ProxyLibrary.INSTANCE.GetSecretWithPrefix() ?: return null
        val res = ptr.getString(0)
        ProxyLibrary.INSTANCE.FreeString(ptr)
        return res
    }

    fun getStats(): String? {
        val ptr = ProxyLibrary.INSTANCE.GetStats() ?: return null
        val res = ptr.getString(0)
        ProxyLibrary.INSTANCE.FreeString(ptr)
        return res
    }

    fun takeLogs(): String? {
        val ptr = ProxyLibrary.INSTANCE.TakeLogs() ?: return null
        val res = ptr.getString(0, "UTF-8")
        ProxyLibrary.INSTANCE.FreeString(ptr)
        return res
    }
}
