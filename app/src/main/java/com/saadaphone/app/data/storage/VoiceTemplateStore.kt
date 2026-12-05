package com.saadaphone.app.data.storage

import com.saadaphone.app.data.model.VoiceTemplate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Stores personalized MFCC voice templates locally on disk inside a private app directory.
 */
class VoiceTemplateStore(
    private val templatesDir: File
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val mutex = Mutex()
    private val _templates = MutableStateFlow<List<VoiceTemplate>>(emptyList())
    val templatesFlow: Flow<List<VoiceTemplate>> = _templates.asStateFlow()

    init {
        if (!templatesDir.exists()) {
            templatesDir.mkdirs()
        }
        _templates.value = loadAllFromDiskSync()
    }

    suspend fun saveTemplate(template: VoiceTemplate) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!templatesDir.exists()) templatesDir.mkdirs()
            val file = templateFile(template.targetId, template.sampleIndex)
            file.writeText(json.encodeToString(template))
            _templates.value = loadAllFromDiskSync()
        }
    }

    suspend fun loadAllTemplates(): List<VoiceTemplate> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val loaded = loadAllFromDiskSync()
            _templates.value = loaded
            loaded
        }
    }

    suspend fun getTemplatesForTarget(targetId: String): List<VoiceTemplate> =
        loadAllTemplates().filter { it.targetId == targetId }.sortedBy { it.sampleIndex }

    suspend fun clearTemplatesForTarget(targetId: String) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val prefix = "${sanitize(targetId)}_sample_"
            templatesDir.listFiles()?.forEach { file ->
                if (file.name.startsWith(prefix) && file.name.endsWith(".json")) {
                    file.delete()
                }
            }
            _templates.value = loadAllFromDiskSync()
        }
    }

    suspend fun clearAllTemplates() = withContext(Dispatchers.IO) {
        mutex.withLock {
            templatesDir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".json")) file.delete()
            }
            _templates.value = emptyList()
        }
    }

    private fun loadAllFromDiskSync(): List<VoiceTemplate> {
        val files = templatesDir.listFiles { file ->
            file.isFile && file.name.endsWith(".json")
        } ?: return emptyList()

        return files.mapNotNull { file ->
            runCatching {
                json.decodeFromString<VoiceTemplate>(file.readText())
            }.getOrNull()
        }.sortedWith(compareBy({ it.targetId }, { it.sampleIndex }))
    }

    private fun templateFile(targetId: String, sampleIndex: Int): File {
        return File(templatesDir, "${sanitize(targetId)}_sample_${sampleIndex}.json")
    }

    private fun sanitize(value: String): String {
        return value.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    }
}
