package com.rupleide.netfix.core.update

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.security.MessageDigest

data class ApkFacts(
    val packageName: String,
    val versionCode: Long,
    val signers: Set<String>,
    val signerHistory: Set<String> = emptySet()
)

enum class UpdateFileProblem(val message: String, val damaged: Boolean) {
    WebPage("Вместо файла пришла веб-страница. Проверьте, не просит ли сеть войти, и попробуйте снова", true),
    Incomplete("Файл скачался не полностью. Попробуйте снова", true),
    NotApk("Скачанный файл повреждён, Android его не откроет. Попробуйте снова", true),
    OtherApp("В файле другое приложение, а не NetFix", true),
    OtherSignature("Android не поставит эту версию поверх вашей: у них разные подписи", false),
    OlderVersion("В файле версия старее вашей. Android не поставит её поверх", false)
}

object UpdateFileCheck {
    private const val HEAD_BYTES = 512

    fun problem(head: ByteArray, size: Long, expectedSize: Long, archive: ApkFacts?, installed: ApkFacts?): UpdateFileProblem? {
        if (!startsLikeZip(head)) return if (startsLikePage(head)) UpdateFileProblem.WebPage else UpdateFileProblem.NotApk
        if (expectedSize > 0 && size != expectedSize) return UpdateFileProblem.Incomplete
        if (archive == null) return UpdateFileProblem.NotApk
        if (installed == null) return null
        if (archive.packageName != installed.packageName) return UpdateFileProblem.OtherApp
        if (!canReplace(installed, archive)) return UpdateFileProblem.OtherSignature
        if (archive.versionCode < installed.versionCode) return UpdateFileProblem.OlderVersion
        return null
    }

    fun canReplace(installed: ApkFacts, archive: ApkFacts): Boolean {
        if (installed.signers.isEmpty() || archive.signers.isEmpty()) return true
        if (installed.signers == archive.signers) return true
        return installed.signers.size == 1 && installed.signers.first() in archive.signerHistory
    }

    fun inspect(context: Context, file: File, expectedSize: Long, compareWithInstalled: Boolean): UpdateFileProblem? {
        val head = file.inputStream().use { input ->
            val buffer = ByteArray(HEAD_BYTES)
            val read = input.read(buffer)
            if (read <= 0) ByteArray(0) else buffer.copyOf(read)
        }
        val manager = context.packageManager
        val archive = if (startsLikeZip(head)) runCatching { manager.getPackageArchiveInfo(file.absolutePath, signatureFlags()) }.getOrNull()?.let(::factsOf) else null
        val installed = if (compareWithInstalled) factsOf(manager.getPackageInfo(context.packageName, signatureFlags())) else null
        return problem(head, file.length(), expectedSize, archive, installed)
    }

    private fun startsLikeZip(head: ByteArray): Boolean =
        head.size >= 4 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() && head[2] == 3.toByte() && head[3] == 4.toByte()

    private fun startsLikePage(head: ByteArray): Boolean =
        String(head, Charsets.UTF_8).trimStart('\uFEFF', ' ', '\n', '\r', '\t').startsWith("<")

    @Suppress("DEPRECATION")
    private fun signatureFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        else PackageManager.GET_SIGNATURES

    @Suppress("DEPRECATION")
    private fun factsOf(info: PackageInfo): ApkFacts {
        val versionCode = PackageInfoCompat.getLongVersionCode(info)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo
            val current = fingerprints(signing?.apkContentsSigners)
            if (signing != null && current.isNotEmpty()) {
                val history = if (signing.hasMultipleSigners()) emptySet() else fingerprints(signing.signingCertificateHistory)
                return ApkFacts(info.packageName, versionCode, current, history)
            }
        }
        return ApkFacts(info.packageName, versionCode, fingerprints(info.signatures))
    }

    private fun fingerprints(signatures: Array<Signature>?): Set<String> =
        signatures?.map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
        }.orEmpty().toSet()
}
