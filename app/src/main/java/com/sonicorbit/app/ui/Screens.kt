package com.sonicorbit.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sonicorbit.app.MainViewModel
import com.sonicorbit.app.audio.Profile
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun SonicOrbitApp(vm: MainViewModel, onPickMusic: () -> Unit) {
    val snack = remember { SnackbarHostState() }
    var tab by remember { mutableIntStateOf(0) }
    val msg = vm.message
    LaunchedEffect(msg) {
        if (msg != null) {
            snack.showSnackbar(msg)
            vm.message = null
        }
    }
    Scaffold(containerColor = SO.Bg, snackbarHost = { SnackbarHost(snack) }) { pad ->
        Row(
            Modifier.padding(pad).fillMaxSize().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfilePanel(vm, onNew = { vm.select(Profile.CUSTOM_TEMPLATE); tab = 1 }, Modifier.weight(0.25f).fillMaxHeight())
            CenterPanel(vm, Modifier.weight(0.43f).fillMaxHeight())
            RightPanel(vm, tab, { tab = it }, onPickMusic, Modifier.weight(0.32f).fillMaxHeight())
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(SO.Panel)
            .border(
                1.dp,
                Brush.linearGradient(listOf(SO.Turq.copy(alpha = 0.45f), SO.Purple.copy(alpha = 0.45f))),
                shape
            )
            .padding(14.dp),
        content = content
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = SO.Turq, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
}

// ---------------------------------------------------------------- Sol: profiller

@Composable
private fun ProfilePanel(vm: MainViewModel, onNew: () -> Unit, modifier: Modifier) {
    Panel(modifier) {
        SectionTitle("SES PROFİLLERİ")
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.allProfiles, key = { it.id }) { p ->
                ProfileRow(p, p.id == vm.selectedId) { vm.select(p) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onNew,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = SO.Purple, contentColor = Color.White)
        ) { Text("+ Yeni Profil") }
    }
}

@Composable
private fun ProfileRow(p: Profile, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val bg by animateColorAsState(if (selected) SO.Turq.copy(alpha = 0.14f) else SO.Panel2, label = "profilArka")
    Column(
        Modifier.fillMaxWidth().clip(shape).background(bg)
            .border(1.dp, if (selected) SO.Turq else Color.Transparent, shape)
            .clickable(onClick = onClick).padding(12.dp)
    ) {
        Text(
            p.name + if (!p.builtIn) "  • kullanıcı" else "",
            color = if (selected) SO.Turq else SO.Text,
            fontWeight = FontWeight.Bold, fontSize = 16.sp
        )
        if (p.description.isNotEmpty()) {
            Text(p.description, color = SO.Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------- Orta: ses alanı

@Composable
private fun CenterPanel(vm: MainViewModel, modifier: Modifier) {
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SonicOrbit", color = SO.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.padding(start = 10.dp))
            Text("Uzamsal Ses Stüdyosu", color = SO.Muted, fontSize = 12.sp)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SoundField(vm.engine.params, vm.pointX, vm.pointY, { x, y -> vm.setPoint(x, y) }, Modifier.fillMaxSize())
        }
        val x = vm.pointX
        val y = vm.pointY
        val ang = ((Math.toDegrees(atan2(x.toDouble(), y.toDouble())) + 360.0) % 360.0).roundToInt()
        Text(
            String.format(Locale.US, "X: %+.2f     Y: %+.2f     Açı: %d°     Uzaklık: %.2f", x, y, ang, hypot(x, y)),
            color = SO.Turq, fontSize = 14.sp, fontWeight = FontWeight.Medium
        )
        val orbit = vm.working.orbitSpeed != 0f
        Text(
            "Profil: ${vm.working.name}" + (if (vm.modified) " (düzenlendi)" else "") +
                (if (orbit) "   •   Yörünge etkin" else ""),
            color = SO.Muted, fontSize = 12.sp
        )
        Text(
            if (vm.headphones) "Çıkış: kulaklık/harici aygıt — kulak gecikmesi sanallaştırması tam etkili."
            else "Çıkış: dahili hoparlör — yan/arka yönlendirme sınırlıdır; en iyi sonuç için kulaklık kullanın.",
            color = SO.Muted, fontSize = 11.sp
        )
    }
}

// ---------------------------------------------------------------- Sağ: sekmeler

@Composable
private fun RightPanel(vm: MainViewModel, tab: Int, onTab: (Int) -> Unit, onPick: () -> Unit, modifier: Modifier) {
    Panel(modifier) {
        val titles = listOf("Oynatıcı", "Profil Ayarları", "Donanım")
        TabRow(
            selectedTabIndex = tab,
            containerColor = Color.Transparent,
            contentColor = SO.Turq
        ) {
            titles.forEachIndexed { i, t ->
                Tab(
                    selected = tab == i, onClick = { onTab(i) },
                    text = { Text(t, fontSize = 12.sp, maxLines = 1) },
                    selectedContentColor = SO.Turq, unselectedContentColor = SO.Muted
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> PlayerTab(vm, onPick)
            1 -> SettingsTab(vm)
            else -> HardwareTab(vm)
        }
    }
}

private fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
}

@Composable
private fun PlayerTab(vm: MainViewModel, onPick: () -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            val title = when {
                vm.playingTest -> "Test sinyali (pembe gürültü + 660 Hz ton)"
                vm.currentIndex in vm.tracks.indices -> vm.tracks[vm.currentIndex].title
                else -> "Çalan parça yok"
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SO.Panel2).padding(12.dp)
            ) {
                Text(title, color = SO.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val dur = vm.durationMs
                val frac = if (dur > 0) (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
                Slider(
                    value = drag ?: frac,
                    onValueChange = { drag = it },
                    onValueChangeFinished = {
                        drag?.let { vm.seekTo((it * dur).toLong()) }
                        drag = null
                    },
                    enabled = dur > 0 && vm.engine.seekable,
                    colors = SliderDefaults.colors(
                        thumbColor = SO.Turq, activeTrackColor = SO.Turq, inactiveTrackColor = SO.Panel
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtTime(vm.positionMs), color = SO.Muted, fontSize = 11.sp)
                    Text(if (dur > 0) fmtTime(dur) else "—", color = SO.Muted, fontSize = 11.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { vm.previous() }, Modifier.weight(1f)) { Text("Önceki", fontSize = 11.sp, maxLines = 1) }
                    Button(
                        onClick = { vm.togglePause() }, Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(containerColor = SO.Turq, contentColor = SO.Bg)
                    ) { Text(if (vm.isPlaying) "Duraklat" else "Oynat", fontSize = 12.sp, maxLines = 1) }
                    OutlinedButton(onClick = { vm.next() }, Modifier.weight(1f)) { Text("Sonraki", fontSize = 11.sp, maxLines = 1) }
                    OutlinedButton(onClick = { vm.stopPlayback() }, Modifier.weight(1f)) { Text("Durdur", fontSize = 11.sp, maxLines = 1) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPick, Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = SO.Purple, contentColor = Color.White)
                ) { Text("Müzik Ekle", fontSize = 12.sp, maxLines = 1) }
                OutlinedButton(onClick = { vm.playTest() }, Modifier.weight(1f)) {
                    Text("Test Sinyali", fontSize = 12.sp, maxLines = 1)
                }
            }
        }
        if (vm.tracks.isEmpty()) {
            item {
                Text(
                    "Henüz müzik yok. \"Müzik Ekle\" ile cihazdan dosya seçin ya da \"Test Sinyali\" ile hemen deneyin.",
                    color = SO.Muted, fontSize = 12.sp
                )
            }
        }
        itemsIndexed(vm.tracks) { i, t ->
            val current = i == vm.currentIndex && !vm.playingTest
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(if (current) SO.Turq.copy(alpha = 0.12f) else SO.Panel2)
                    .clickable { vm.play(i) }.padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    t.title, Modifier.weight(1f), color = if (current) SO.Turq else SO.Text,
                    fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = { vm.removeTrack(i) }) { Text("Sil", color = SO.Muted, fontSize = 12.sp) }
            }
        }
    }
}

// ---------------------------------------------------------------- Profil ayarları

private class Spec(
    val label: String,
    val hint: String,
    val range: ClosedFloatingPointRange<Float>,
    val unit: String,
    val get: (Profile) -> Float,
    val set: (Profile, Float) -> Profile
)

private val SPECS = listOf(
    Spec("Konumsal dağılım", "Sesi, noktanın konumuna göre altı sanal hoparlöre dağıtır (0 = yalnızca stereo pan).", 0f..1f, "",
        { it.spread }, { p, v -> p.copy(spread = v) }),
    Spec("Stereo genişlik", "0 = mono, 1 = orijinal, 2 = çok geniş.", 0f..2f, "",
        { it.width }, { p, v -> p.copy(width = v) }),
    Spec("Kafa gölgesi", "Kulaklar arası gecikme ve tiz kaybı (ITD/ILD).", 0f..1f, "",
        { it.headShadow }, { p, v -> p.copy(headShadow = v) }),
    Spec("Arka karartma", "Arkadaki sanal hoparlörleri matlaştırır; ön/arka algısını güçlendirir.", 0f..1f, "",
        { it.rearDamping }, { p, v -> p.copy(rearDamping = v) }),
    Spec("Oda yankısı", "Derinlik ve mekân hissi.", 0f..1f, "",
        { it.reverb }, { p, v -> p.copy(reverb = v) }),
    Spec("Bas", "120 Hz altı güçlendirme (alçak raf).", -6f..12f, " dB",
        { it.bassDb }, { p, v -> p.copy(bassDb = v) }),
    Spec("Yörünge hızı", "Ses noktası etrafınızda döner. Eksi = sola, artı = sağa, 0 = kapalı.", -0.4f..0.4f, " tur/sn",
        { it.orbitSpeed }, { p, v -> p.copy(orbitSpeed = v) }),
    Spec("Yörünge yarıçapı", "Dönüş sırasında merkezden uzaklık.", 0.2f..1f, "",
        { it.orbitRadius }, { p, v -> p.copy(orbitRadius = v) }),
    Spec("Çıkış seviyesi", "Genel ses seviyesi.", -12f..6f, " dB",
        { it.outputDb }, { p, v -> p.copy(outputDb = v) })
)

@Composable
private fun SettingsTab(vm: MainViewModel) {
    var name by remember(vm.selectedId) { mutableStateOf(if (vm.working.builtIn) "" else vm.working.name) }
    val isUser = vm.userProfiles.any { it.id == vm.selectedId }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text(
                "Seçili: ${vm.working.name}" + if (vm.modified) "  (değiştirildi)" else "",
                color = SO.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp
            )
            Text(
                "Kaydırıcılar canlı olarak çalan sese uygulanır. Hazır profiller değiştirilmez; kendi adınızla kaydedin.",
                color = SO.Muted, fontSize = 11.sp
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = name, onValueChange = { name = it },
                label = { Text("Profil adı") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
        }
        items(SPECS) { s ->
            val v = s.get(vm.working)
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.label, color = SO.Text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(String.format(Locale.US, "%.2f", v) + s.unit, color = SO.Turq, fontSize = 13.sp)
                }
                Text(s.hint, color = SO.Muted, fontSize = 10.sp)
                Slider(
                    value = v.coerceIn(s.range.start, s.range.endInclusive),
                    onValueChange = { nv -> vm.edit { s.set(it, nv) } },
                    valueRange = s.range,
                    colors = SliderDefaults.colors(
                        thumbColor = SO.Turq, activeTrackColor = SO.Turq, inactiveTrackColor = SO.Panel2
                    )
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.saveWorking(name) }, Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = SO.Turq, contentColor = SO.Bg)
                ) { Text("Kaydet", fontSize = 12.sp) }
                OutlinedButton(onClick = { vm.resetWorking() }, Modifier.weight(1f)) { Text("Sıfırla", fontSize = 12.sp) }
                OutlinedButton(onClick = { vm.deleteSelected() }, Modifier.weight(1f), enabled = isUser) {
                    Text("Sil", fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ---------------------------------------------------------------- Donanım

@Composable
private fun HardwareTab(vm: MainViewModel) {
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SO.Panel2).padding(12.dp)
            ) {
                Text("Dürüst bilgi", color = SO.Purple, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "HONOR Pad X9'un 6 hoparlörü (yatayda solda 2, sağda 2, altta 2) üreticinin kendi ses " +
                        "yazılımı tarafından sürülür. Android uygulamalarına yalnızca stereo çıkış açılır; " +
                        "hoparlör sürücülerine tek tek erişilemez. Ekrandaki altı hoparlör, kulak gecikmesi, " +
                        "tiz filtreleme ve yankı ile çalışan SANAL bir modeldir. Etki en iyi kulaklıkta duyulur; " +
                        "tablet hoparlöründe yan/arka yönlendirme sınırlıdır.",
                    color = SO.Text, fontSize = 11.sp, lineHeight = 15.sp
                )
            }
        }
        item {
            Text("Cihazdan okunan değerler", color = SO.Turq, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        items(vm.hardware) { (k, v) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(k, color = SO.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Text(v, color = SO.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
        }
        item {
            val e = vm.engine
            Spacer(Modifier.height(6.dp))
            Text("Ses motoru (son çalmadan)", color = SO.Turq, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Düşük gecikme modu", color = SO.Muted, fontSize = 12.sp)
                Text(if (e.performanceModeLowLatency) "Etkin" else "Etkin değil / henüz çalmadı", color = SO.Text, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tampon süresi", color = SO.Muted, fontSize = 12.sp)
                Text("${e.bufferMs} ms", color = SO.Text, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Kesinti (underrun)", color = SO.Muted, fontSize = 12.sp)
                Text("${e.underruns}", color = SO.Text, fontSize = 12.sp)
            }
            OutlinedButton(onClick = { vm.refreshHardware() }, Modifier.fillMaxWidth()) { Text("Yenile", fontSize = 12.sp) }
            Spacer(Modifier.height(12.dp))
        }
    }
}
