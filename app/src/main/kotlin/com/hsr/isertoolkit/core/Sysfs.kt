package com.hsr.isertoolkit.core

import java.io.File

/** Pembacaan sysfs yang tidak melempar; null = tidak ada atau tidak boleh dibaca (sepolicy). */
object Sysfs {
    fun read(path: String): String? = try { File(path).readText().trim() } catch (e: Exception) { null }
    fun readInt(path: String): Int? = read(path)?.toIntOrNull()
    fun exists(path: String): Boolean = try { File(path).exists() } catch (e: Exception) { false }
    fun list(path: String): List<File> = try { File(path).listFiles()?.toList() ?: emptyList() } catch (e: Exception) { emptyList() }
}
