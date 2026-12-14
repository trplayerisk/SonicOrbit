package com.sonicorbit.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sonicorbit.app.audio.AudioEngine
import com.sonicorbit.app.audio.FileDecoder
import com.sonicorbit.app.audio.Profile
import com.sonicorbit.app.audio.TestSignalSource
import com.sonicorbit.app.data.HardwareInfo
import com.sonicorbit.app.data.Store
import com.sonicorbit.app.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val engine = AudioEngine()
    private val store = Store(app)

    val tracks = mutableStateListOf<Track>()
    val userProfiles = mutableStateListOf<Profile>()

    var currentIndex by mutableStateOf(-1)
        private set
    var playingTest by mutableStateOf(false)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var positionMs by mutableLongStateOf(0L)
        private set
    var durationMs by mutableLongStateOf(-1L)
        private set

    var selectedId by mutableStateOf("3d")
        private set
    var working by mutableStateOf(Profile.BUILT_IN[2])
        private set
    var modified by mutableStateOf(false)
        private set

    var pointX by mutableFloatStateOf(0f)
        private set
    var pointY by mutableFloatStateOf(0.5f)
        private set

    var message by mutableStateOf<String?>(null)
    var hardware by mutableStateOf<List<Pair<String, String>>>(emptyList())
        private set
    var headphones by mutableStateOf(false)
        private set

    val allProfiles: List<Profile> get() = Profile.BUILT_IN.dropLast(1) + userProfiles + Profile.BUILT_IN.last()

    init {
        tracks.addAll(store.loadTracks())
        userProfiles.addAll(store.loadProfiles())
        allProfiles.firstOrNull { it.id == store.lastProfileId }?.let { select(it) }
            ?: select(Profile.BUILT_IN[2])
        engine.onEnded = { viewModelScope.launch { onTrackEnded() } }
        engine.onError = { m -> viewModelScope.launch { isPlaying = false; message = "Ses hatası: $m" } }
        refreshHardware()
        viewModelScope.launch {
            while (true) {
                delay(250)
                if (engine.isActive) {
                    positionMs = engine.positionMs
                    durationMs = engine.durationMs
                    isPlaying = !engine.isPaused
                }
            }
        }
    }

    fun refreshHardware() {
        val ctx = getApplication<Application>()
        hardware = HardwareInfo.collect(ctx)
        headphones = HardwareInfo.headphonesConnected(ctx)
    }

    // ---------- Ses noktası ----------
    fun setPoint(x: Float, y: Float) {
        val r = hypot(x, y)
        val k = if (r > 1f) 1f / r else 1f
        pointX = x * k
        pointY = y * k
        engine.params.x = pointX
        engine.params.y = pointY
    }

    // ---------- Profiller ----------
    fun select(p: Profile) {
        selectedId = p.id
        working = p
        modified = false
        engine.params.profile = p
        store.lastProfileId = p.id
        setPoint(pointX, pointY)
    }

    fun edit(transform: (Profile) -> Profile) {
        working = transform(working)
        modified = true
        engine.params.profile = working
    }

    fun resetWorking() {
        allProfiles.firstOrNull { it.id == selectedId }?.let { select(it) }
    }

    fun saveWorking(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) { message = "Lütfen profil için bir ad yazın."; return }
        if (Profile.BUILT_IN.any { it.name.equals(clean, true) }) {
            message = "Bu ad hazır bir profile ait; farklı bir ad seçin."; return
        }
        val existing = userProfiles.indexOfFirst { it.name.equals(clean, true) }
        val id = if (existing >= 0) userProfiles[existing].id else "u_" + System.currentTimeMillis()
        val p = working.copy(id = id, name = clean, builtIn = false)
        if (existing >= 0) userProfiles[existing] = p else userProfiles.add(p)
        store.saveProfiles(userProfiles.toList())
        select(p)
        message = "\"$clean\" profili kaydedildi."
    }

    fun deleteSelected() {
        val idx = userProfiles.indexOfFirst { it.id == selectedId }
        if (idx < 0) return
        val name = userProfiles[idx].name
        userProfiles.removeAt(idx)
        store.saveProfiles(userProfiles.toList())
        select(Profile.BUILT_IN[2])
        message = "\"$name\" profili silindi."
    }

    // ---------- Müzik ----------
    fun addTracks(uris: List<Uri>) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            var added = 0
            withContext(Dispatchers.IO) {
                for (u in uris) {
                    try {
                        ctx.contentResolver.takePersistableUriPermission(
                            u, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    } catch (_: Exception) {}
                    if (tracks.none { it.uri == u.toString() }) {
                        val t = Track(u.toString(), store.displayName(u))
                        withContext(Dispatchers.Main) { tracks.add(t) }
                        added++
                    }
                }
            }
            store.saveTracks(tracks.toList())
            message = if (added > 0) "$added parça eklendi." else "Seçilen parçalar zaten listede."
        }
    }

    fun removeTrack(i: Int) {
        if (i !in tracks.indices) return
        if (i == currentIndex && !playingTest) stopPlayback()
        tracks.removeAt(i)
        if (currentIndex > i) currentIndex--
        store.saveTracks(tracks.toList())
    }

    fun play(i: Int) {
        if (i !in tracks.indices) return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            try {
                val src = withContext(Dispatchers.IO) { FileDecoder(ctx, Uri.parse(tracks[i].uri)) }
                currentIndex = i
                playingTest = false
                positionMs = 0
                durationMs = src.durationMs
                engine.start(src)
                isPlaying = true
            } catch (e: Exception) {
                message = "\"${tracks[i].title}\" çalınamadı: ${e.message ?: "bilinmeyen hata"}"
            }
        }
    }

    fun playTest() {
        currentIndex = -1
        playingTest = true
        positionMs = 0
        durationMs = -1
        engine.start(TestSignalSource())
        isPlaying = true
    }

    fun togglePause() {
        if (!engine.isActive) {
            if (currentIndex in tracks.indices) play(currentIndex)
            else if (tracks.isNotEmpty()) play(0)
            else playTest()
            return
        }
        if (engine.isPaused) { engine.resume(); isPlaying = true } else { engine.pause(); isPlaying = false }
    }

    fun pauseIfPlaying() {
        if (engine.isActive && !engine.isPaused) { engine.pause(); isPlaying = false }
    }

    fun next() { if (tracks.isNotEmpty()) play(if (currentIndex + 1 < tracks.size) currentIndex + 1 else 0) }
    fun previous() {
        if (tracks.isEmpty()) return
        if (positionMs > 3000 && engine.seekable) { seekTo(0); return }
        play(if (currentIndex > 0) currentIndex - 1 else tracks.size - 1)
    }

    fun seekTo(ms: Long) {
        if (engine.seekable) { engine.seek(ms); positionMs = ms }
    }

    fun stopPlayback() {
        engine.stop()
        isPlaying = false
        positionMs = 0
    }

    private fun onTrackEnded() {
        isPlaying = false
        if (!playingTest && tracks.size > 1) next()
    }

    override fun onCleared() {
        engine.onEnded = null
        engine.stop()
    }
}
