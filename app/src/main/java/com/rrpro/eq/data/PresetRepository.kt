package com.rrpro.eq.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rrpro.eq.domain.model.ClarityConfig
import com.rrpro.eq.domain.model.CompressorConfig
import com.rrpro.eq.domain.model.EqBand
import com.rrpro.eq.domain.model.EqBandCount
import com.rrpro.eq.domain.model.EqConfig
import com.rrpro.eq.domain.model.LimiterConfig
import com.rrpro.eq.domain.model.ModuleId
import com.rrpro.eq.domain.model.PresetConfig
import com.rrpro.eq.domain.model.PresetSummary
import com.rrpro.eq.domain.model.SpatialConfig
import com.rrpro.eq.domain.model.SurroundMode
import com.rrpro.eq.domain.model.VirtualizerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

private val Context.presetDataStore by preferencesDataStore(name = "rrproeq_prefs")

/**
 * Penyimpanan preset lokal:
 *  - library.json di filesDir (payload penuh, ekspor/impor JSON kompatibel)
 *  - DataStore untuk ID preset aktif (preferensi ringan)
 * Preset bawaan dibuat deterministik dan tidak ditimpa impor.
 */
class PresetRepository(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val libraryFile = File(context.filesDir, "presets/library.json")

    private val _custom = MutableStateFlow<List<PresetConfig>>(emptyList())
    val presets: StateFlow<List<PresetConfig>> =
        kotlinx.coroutines.flow.combine(_custom, builtinsFlow()) { custom, builtins -> builtins + custom }
            .stateIn(scope, SharingStarted.Lazily, builtins())

    val activePresetId: Flow<String?> = context.presetDataStore.data.map { it[KEY_ACTIVE_ID] }

    suspend fun setActive(id: String) {
        context.presetDataStore.edit { it[KEY_ACTIVE_ID] = id }
    }

    init {
        scope.launchLoad()
    }

    private fun CoroutineScope.launchLoad() = kotlinx.coroutines.launch {
        _custom.value = runCatching {
            if (libraryFile.exists()) {
                val wrapper = json.decodeFromString<LibraryFile>(libraryFile.readText())
                wrapper.presets.filterNot { it.builtin }
            } else emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun save(preset: PresetConfig) {
        val merged = (_custom.value.filterNot { it.id == preset.id }) + preset.copy(builtin = false)
        persist(merged)
        _custom.value = merged
        setActive(preset.id)
    }

    suspend fun delete(id: String) {
        val merged = _custom.value.filterNot { it.id == id }
        persist(merged)
        _custom.value = merged
    }

    suspend fun exportAllTo(uri: Uri) {
        val payload = json.encodeToString(LibraryFile.serializer(), LibraryFile(presets.value.filterNot { it.builtin }))
        context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) }
    }

    /** @return jumlah preset baru yang masuk. */
    suspend fun importFrom(uri: Uri): Int {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: return 0
        val wrapper = runCatching { json.decodeFromString<LibraryFile>(raw) }.getOrNull() ?: return 0
        val existingIds = _custom.value.map { it.id }.toSet()
        val incoming = wrapper.presets.filterNot { it.builtin && it.id in existingIds }
        val merged = _custom.value + incoming.map { it.copy(id = if (it.id in existingIds) UUID.randomUUID().toString() else it.id) }
        persist(merged)
        _custom.value = merged
        return incoming.size
    }

    private suspend fun persist(list: List<PresetConfig>) {
        libraryFile.parentFile?.mkdirs()
        val wrapper = LibraryFile(list)
        libraryFile.writeText(json.encodeToString(LibraryFile.serializer(), wrapper))
    }

    fun summaries(list: List<PresetConfig>): List<PresetSummary> =
        list.map { PresetSummary(it.id, it.name, it.builtin, it.createdAtMs, it.note) }

    private fun builtinsFlow(): Flow<List<PresetConfig>> = kotlinx.coroutines.flow.flowOf(builtins())

    companion object {
        private val KEY_ACTIVE_ID = stringPreferencesKey("active_preset_id")

        fun builtins(): List<PresetConfig> = listOf(
            flatReference(),
            vocalWarm(),
            edmBassPump(),
            podcastBroadcast(),
            liveStage(),
            acousticRoom()
        )

        private fun flatReference() = PresetConfig(
            id = "builtin.flat", name = "Flat Reference", builtin = true, createdAtMs = 0L,
            eq = EqConfig.default(EqBandCount.TEN)
        )

        private fun vocalWarm() = PresetConfig(
            id = "builtin.vocal", name = "Vocal Warm", builtin = true,
            eq = EqConfig(bandCount = EqBandCount.TEN, bands = listOf(
                EqBand(0, 31f, -3f, 1.2f), EqBand(4, 500f, -1.5f, 1.0f),
                EqBand(5, 1000f, 1.5f, 1.1f), EqBand(6, 2000f, 2f, 1.2f),
                EqBand(7, 4000f, 1f, 1.0f)
            )),
            compressor = CompressorConfig(thresholdDb = -18f, ratio = 3f, attackMs = 25f, releaseMs = 220f, makeupGainDb = 4f),
            limiter = LimiterConfig(ceilingDb = -1f),
            clarity = ClarityConfig(presenceDb = 2.5f, harmonicAmount = 0.3f),
            virtualizer = VirtualizerConfig(width = 0.5f, depth = 0.35f),
            spatial = SpatialConfig(mode = SurroundMode.ROOM, blend = 0.25f)
        )

        private fun edmBassPump() = PresetConfig(
            id = "builtin.edm", name = "EDM / Bass Pump", builtin = true,
            eq = EqConfig(bandCount = EqBandCount.TEN, bands = listOf(
                EqBand(0, 31f, 2.5f, 1.0f), EqBand(1, 63f, 2f, 1.0f),
                EqBand(2, 125f, 1f, 1.0f), EqBand(3, 250f, -2f, 1.2f),
                EqBand(9, 16000f, 1f, 0.9f)
            )),
            compressor = CompressorConfig(thresholdDb = -11f, ratio = 5f, attackMs = 12f, releaseMs = 180f, makeupGainDb = 6f),
            limiter = LimiterConfig(ceilingDb = -0.5f, releaseMs = 45f),
            clarity = ClarityConfig(presenceDb = 1f, harmonicAmount = 0.35f),
            virtualizer = VirtualizerConfig(width = 0.75f, depth = 0.55f),
            spatial = SpatialConfig(mode = SurroundMode.STAGE, blend = 0.35f)
        )

        private fun podcastBroadcast() = PresetConfig(
            id = "builtin.podcast", name = "Podcast Broadcast", builtin = true,
            eq = EqConfig(bandCount = EqBandCount.TEN, bands = listOf(
                EqBand(0, 31f, -4f, 1.4f), EqBand(1, 63f, -3f, 1.2f),
                EqBand(5, 1000f, 1f, 1.0f), EqBand(6, 2000f, 2.5f, 1.1f),
                EqBand(7, 4000f, 1.5f, 1.0f)
            )),
            compressor = CompressorConfig(thresholdDb = -20f, ratio = 2f, attackMs = 15f, releaseMs = 200f, makeupGainDb = 5f),
            limiter = LimiterConfig(ceilingDb = -1.5f),
            clarity = ClarityConfig(presenceDb = 3f, harmonicAmount = 0.22f),
            virtualizer = VirtualizerConfig(width = 0.35f, depth = 0.2f),
            spatial = SpatialConfig(mode = SurroundMode.OFF, blend = 0f)
        )

        private fun liveStage() = PresetConfig(
            id = "builtin.live", name = "Live Stage", builtin = true,
            compressor = CompressorConfig(thresholdDb = -14f, ratio = 4f, attackMs = 18f, releaseMs = 300f, makeupGainDb = 4f),
            limiter = LimiterConfig(ceilingDb = -1f, releaseMs = 70f),
            virtualizer = VirtualizerConfig(width = 0.65f, depth = 0.6f),
            spatial = SpatialConfig(mode = SurroundMode.HALL, blend = 0.45f, decaySec = 2.4f)
        )

        private fun acousticRoom() = PresetConfig(
            id = "builtin.acoustic", name = "Akustik Ruang", builtin = true,
            eq = EqConfig(bandCount = EqBandCount.TEN, bands = listOf(
                EqBand(3, 250f, -1.5f, 1.1f), EqBand(8, 8000f, 1.5f, 0.9f)
            )),
            compressor = CompressorConfig(thresholdDb = -22f, ratio = 2.5f, attackMs = 30f, releaseMs = 280f, makeupGainDb = 3f),
            clarity = ClarityConfig(presenceDb = 1.5f, harmonicAmount = 0.25f),
            spatial = SpatialConfig(mode = SurroundMode.ROOM, blend = 0.3f)
        )
    }

    @Serializable
    private data class LibraryFile(val presets: List<PresetConfig> = emptyList())
}
