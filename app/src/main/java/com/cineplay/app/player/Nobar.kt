package com.cineplay.app.player

import android.os.SystemClock
import android.webkit.WebView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.delay
import org.json.JSONObject

object Nobar {
    var code by mutableStateOf<String?>(null)
    var created: String? = null
    // Tes 1 HP: video yang dibisukan tidak merebut audio focus, jadi aplikasi satunya tidak terjeda.
    var muted by mutableStateOf(false)
    var chatOpen by mutableStateOf(true)
    private var frame: JavaScriptReplyProxy? = null
    private var seenAt = 0L
    private var position = 0.0
    private var playing = false

    fun uid() = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
    fun room(code: String) = FirebaseFirestore.getInstance().collection("watch_rooms").document(code)
    fun connected() = SystemClock.elapsedRealtime() - seenAt < 3000

    fun create(type: String, id: Int, onDone: () -> Unit, onFail: (String) -> Unit) {
        val uid = uid() ?: return onFail("Login dulu lewat tab Library.")
        val new = (1..6).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString("")
        val data = mapOf(
            "hostId" to uid, "type" to type, "mediaId" to id, "season" to 1,
            "episode" to 1, "serverId" to "", "position" to 0.0, "playing" to false
        )
        room(new).set(data)
            .addOnSuccessListener { created = new; code = new; countNobar(); onDone() }
            .addOnFailureListener { onFail("Gagal membuat room. Cek koneksi.") }
    }

    fun countNobar() {
        val uid = uid() ?: return
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .set(mapOf("nobarCount" to FieldValue.increment(1)), SetOptions.merge())
    }

    fun leave() {
        val current = code ?: return
        if (created == current) room(current).delete()
        code = null
    }

    fun install(webView: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
            !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) return
        WebViewCompat.addWebMessageListener(webView, "CinePlaySync", setOf("*")) { _, msg, _, _, reply ->
            runCatching {
                val o = JSONObject(msg.data.orEmpty())
                position = o.getDouble("t")
                playing = o.getBoolean("p")
                frame = reply
                seenAt = SystemClock.elapsedRealtime()
            }
        }
        WebViewCompat.addDocumentStartJavaScript(webView, SCRIPT, setOf("*"))
    }

    fun hostState() = position to playing

    fun follow(target: Double, play: Boolean) {
        frame?.postMessage(JSONObject().put("t", target).put("p", play).put("m", muted).toString())
    }

    fun applyMute() {
        frame?.postMessage(JSONObject().put("m", muted).toString())
    }

    // Video pendek diabaikan supaya iklan tidak ikut disinkronkan.
    private val SCRIPT = """
        (function () {
            var bridge = window.CinePlaySync;
            if (!bridge || window.__cpSync) return;
            window.__cpSync = true;
            var lastSeek = 0;
            function video() {
                var list = document.querySelectorAll('video');
                for (var i = 0; i < list.length; i++) if (list[i].duration > 120) return list[i];
                return null;
            }
            setInterval(function () {
                var v = video();
                if (v) bridge.postMessage(JSON.stringify({ t: v.currentTime, p: !v.paused && v.readyState > 2 }));
            }, 1000);
            bridge.onmessage = function (e) {
                var v = video();
                if (!v) return;
                var s = JSON.parse(e.data);
                v.muted = s.m;
                if (s.t === undefined) return;
                var behind = s.t - v.currentTime;
                var rate = 1;
                if (Math.abs(behind) > (s.p ? 1.2 : 0.3) && Date.now() - lastSeek > 4000 && v.readyState > 0) {
                    lastSeek = Date.now();
                    v.currentTime = s.t + (s.p ? 0.8 : 0);
                } else if (s.p && Math.abs(behind) > 0.2) {
                    rate = 1 + Math.max(-0.12, Math.min(0.12, behind / 4));
                }
                v.playbackRate = rate;
                if (s.p && v.paused) v.play().catch(function () {});
                if (!s.p && !v.paused) v.pause();
            };
        })();
    """.trimIndent()
}

@Composable
fun NobarJoinDialog(onOpen: (String, Int, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun join() {
        if (Nobar.uid() == null) { error = "Login dulu lewat tab Library."; return }
        Nobar.room(input).get()
            .addOnSuccessListener { d ->
                val t = d.getString("type")
                val m = d.getLong("mediaId")
                if (t == null || m == null) { error = "Room tidak ditemukan."; return@addOnSuccessListener }
                Nobar.created = null
                Nobar.code = input
                Nobar.countNobar()
                onDismiss()
                onOpen(t, m.toInt(), d.getLong("season")?.toInt() ?: 1, d.getLong("episode")?.toInt() ?: 1)
            }
            .addOnFailureListener { error = "Gagal. Cek koneksi." }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gabung nobar") },
        text = {
            Column {
                OutlinedTextField(input, { input = it.uppercase().filter(Char::isLetterOrDigit).take(6) },
                    label = { Text("Kode room") }, singleLine = true)
                error?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = ::join, enabled = input.length == 6) { Text("Gabung") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
fun NobarBar(
    visible: Boolean, type: String, id: Int, episode: Int, serverId: String?,
    onServer: (String) -> Unit, onEpisode: (Int) -> Unit
) {
    val code = Nobar.code ?: return
    var room by remember(code) { mutableStateOf<DocumentSnapshot?>(null) }
    var receivedAt by remember(code) { mutableLongStateOf(0L) }
    var connected by remember { mutableStateOf(false) }
    var failed by remember(code) { mutableStateOf(false) }
    var offline by remember(code) { mutableStateOf(true) }

    DisposableEffect(code) {
        // INCLUDE wajib: tanpa ini konfirmasi server tidak pernah terkirim kalau datanya sama.
        val reg = Nobar.room(code).addSnapshotListener(MetadataChanges.INCLUDE) { d, e ->
            if (e != null) failed = true
            if (d == null) return@addSnapshotListener
            offline = d.metadata.isFromCache
            if (!d.exists()) {
                if (!offline) Nobar.code = null
            } else {
                if (room == null || room?.get("tick") != d.get("tick")) receivedAt = SystemClock.elapsedRealtime()
                room = d
                if (!offline) failed = false
            }
        }
        onDispose { reg.remove() }
    }

    val r = room
    val isHost = r != null && Nobar.created == code
    val sameTitle = r != null && r.getString("type") == type && r.getLong("mediaId") == id.toLong()
    val latestEpisode by rememberUpdatedState(episode)
    val latestServer by rememberUpdatedState(serverId)

    LaunchedEffect(r?.getString("serverId"), r?.getLong("episode"), serverId, episode) {
        if (r == null || isHost || !sameTitle) return@LaunchedEffect
        val e = r.getLong("episode")?.toInt() ?: episode
        val s = r.getString("serverId").orEmpty()
        if (e != episode) onEpisode(e) else if (s.isNotEmpty() && s != serverId) onServer(s)
    }

    LaunchedEffect(code, isHost, sameTitle) {
        var tick = 0
        var lastPlaying = false
        while (sameTitle) {
            delay(1000)
            connected = Nobar.connected()
            if (isHost) {
                Nobar.applyMute()
                val (pos, play) = Nobar.hostState()
                val playing = connected && play
                if (tick++ % 3 == 0 || playing != lastPlaying) {
                    lastPlaying = playing
                    val data = mutableMapOf<String, Any>(
                        "episode" to latestEpisode, "serverId" to latestServer.orEmpty(),
                        "playing" to playing, "tick" to System.currentTimeMillis()
                    )
                    if (connected) data["position"] = pos
                    Nobar.room(code).update(data).addOnFailureListener { failed = true }
                }
            } else {
                val d = room ?: continue
                val age = (SystemClock.elapsedRealtime() - receivedAt) / 1000.0
                // Lebih dari 10 detik tanpa kabar dari host: jeda.
                val play = d.getBoolean("playing") == true && age < 10
                Nobar.follow((d.getDouble("position") ?: 0.0) + if (play) age else 0.0, play)
            }
        }
    }

    if (visible) Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(Nobar.chatOpen, { Nobar.chatOpen = true }, { Text("Chat") })
        FilterChip(!Nobar.chatOpen, { Nobar.chatOpen = false }, { Text("Server & Episode") })
    }

    if (visible) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        val status = when {
            failed -> "Gagal tersambung"
            r == null -> "Menyambung"
            !sameTitle -> "Room ini untuk tontonan lain"
            connected -> if (isHost) "Kamu host" else "Sinkron aktif"
            else -> "Video belum terhubung"
        }
        Text("Nobar $code • $status" + if (r != null && offline) " (belum ke server)" else "", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { Nobar.muted = !Nobar.muted }) {
            Text(if (Nobar.muted) "Suara: mati" else "Suara: nyala")
        }
        TextButton(onClick = { Nobar.leave() }) { Text("Keluar") }
    }
}
