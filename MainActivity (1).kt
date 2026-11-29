package com.twophone.arcade

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlin.math.abs
import kotlin.random.Random

interface Game {
    val view: View
    fun onMessage(m: String)
}

class MainActivity : Activity() {

    private lateinit var client: ConnectionsClient
    private var endpoint: String? = null
    private var current: Game? = null
    private var afterPerms: (() -> Unit)? = null
    private var requesting = false
    private val myName: String = Build.MODEL ?: "Phone"
    private val service = "com.twophone.arcade"

    var isHost = false
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        client = Nearby.getConnectionsClient(this)
        home("")
    }

    override fun onDestroy() {
        client.stopAllEndpoints()
        super.onDestroy()
    }

    // ---------- small UI helpers (shared with the games) ----------

    fun dp(i: Int): Int = (i * resources.displayMetrics.density).toInt()

    fun txt(s: String, size: Float = 20f): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.WHITE)
        t.setPadding(dp(8), dp(8), dp(8), dp(8))
        return t
    }

    fun btn(s: String, f: () -> Unit): Button {
        val b = Button(this)
        b.text = s
        b.setOnClickListener { f() }
        return b
    }

    fun col(vararg v: View): LinearLayout {
        val l = LinearLayout(this)
        l.orientation = LinearLayout.VERTICAL
        l.gravity = Gravity.CENTER
        l.setPadding(dp(24), dp(24), dp(24), dp(24))
        l.setBackgroundColor(Color.rgb(27, 31, 59))
        for (x in v) l.addView(x)
        return l
    }

    // ---------- screens ----------

    private fun home(status: String) {
        current = null
        endpoint = null
        requesting = false
        client.stopAdvertising()
        client.stopDiscovery()
        client.stopAllEndpoints()
        setContentView(
            col(
                txt("2-Phone Arcade", 30f),
                txt("Play with a friend, no internet needed.\nTurn on Bluetooth, Wi-Fi and Location on both phones.", 16f),
                txt(status, 16f),
                btn("Host a game") { start(true) },
                btn("Join a game") { start(false) }
            )
        )
    }

    private fun waiting(text: String) {
        setContentView(col(txt(text, 20f), btn("Cancel") { home("") }))
    }

    fun menu() {
        current = null
        setContentView(
            col(
                txt("Connected!", 28f),
                txt("Pick a game. It starts on both phones.", 16f),
                btn("Tap Race") { pick("tap") },
                btn("Tic-Tac-Toe") { pick("ttt") },
                btn("Pong") { pick("pong") },
                btn("Quiz Duel") { pick("quiz") },
                btn("Disconnect") { home("") }
            )
        )
    }

    private fun pick(g: String) {
        send("START:$g")
        launch(g)
    }

    private fun launch(g: String) {
        val game: Game = when (g) {
            "tap" -> TapRace(this)
            "ttt" -> TicTacToe(this)
            "pong" -> Pong(this)
            else -> Quiz(this)
        }
        current = game
        setContentView(game.view)
    }

    // ---------- permissions ----------

    private fun perms(): List<String> {
        val l = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) l.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        if (Build.VERSION.SDK_INT >= 31) {
            l.add(Manifest.permission.BLUETOOTH_SCAN)
            l.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            l.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        l.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        l.add(Manifest.permission.ACCESS_FINE_LOCATION)
        return l
    }

    // Everything except precise location is required (approximate location is enough).
    private fun mustHave(): List<String> =
        perms().filter { it != Manifest.permission.ACCESS_FINE_LOCATION }

    private fun granted(p: String): Boolean =
        checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun needPerms(then: () -> Unit) {
        if (mustHave().all { granted(it) }) {
            then()
        } else {
            afterPerms = then
            requestPermissions(perms().filter { !granted(it) }.toTypedArray(), 1)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (mustHave().all { granted(it) }) {
            afterPerms?.invoke()
        } else {
            home("Permissions are needed to find the other phone.")
        }
    }

    // ---------- Nearby Connections ----------

    private fun start(host: Boolean) {
        isHost = host
        needPerms { if (host) advertise() else discover() }
    }

    private fun advertise() {
        waiting("Waiting for your friend to join...\n(They tap \"Join a game\")")
        val opts = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_POINT_TO_POINT).build()
        client.startAdvertising(myName, service, connCb, opts)
            .addOnFailureListener { home("Could not host: ${it.message}") }
    }

    private fun discover() {
        waiting("Looking for a host nearby...\n(Your friend taps \"Host a game\")")
        val opts = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_POINT_TO_POINT).build()
        client.startDiscovery(service, object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(id: String, info: DiscoveredEndpointInfo) {
                if (requesting) return
                requesting = true
                client.stopDiscovery()
                client.requestConnection(myName, id, connCb)
                    .addOnFailureListener { home("Could not connect: ${it.message}") }
            }

            override fun onEndpointLost(id: String) {}
        }, opts).addOnFailureListener { home("Could not search: ${it.message}") }
    }

    private val connCb = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(id: String, info: ConnectionInfo) {
            client.acceptConnection(id, payloadCb)
        }

        override fun onConnectionResult(id: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                endpoint = id
                client.stopAdvertising()
                client.stopDiscovery()
                menu()
            } else {
                home("Connection failed. Try again.")
            }
        }

        override fun onDisconnected(id: String) {
            home("Disconnected from your friend.")
        }
    }

    private val payloadCb = object : PayloadCallback() {
        override fun onPayloadReceived(id: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            handle(String(bytes, Charsets.UTF_8))
        }

        override fun onPayloadTransferUpdate(id: String, update: PayloadTransferUpdate) {}
    }

    fun send(msg: String) {
        val e = endpoint ?: return
        client.sendPayload(e, Payload.fromBytes(msg.toByteArray(Charsets.UTF_8)))
    }

    private fun handle(msg: String) {
        if (msg.startsWith("START:")) {
            launch(msg.substring(6))
        } else if (msg == "MENU") {
            menu()
        } else {
            current?.onMessage(msg)
        }
    }
}

// =====================================================================
// GAME 1: TAP RACE
// =====================================================================
class TapRace(private val a: MainActivity) : Game {
    private val goal = 50
    private var mine = 0
    private var theirs = 0
    private var over = false
    private val info = a.txt("First to $goal taps wins!", 22f)
    private val score = a.txt("You 0  |  Friend 0", 20f)
    private val tap = Button(a)
    override val view: View

    init {
        tap.text = "TAP!"
        tap.textSize = 40f
        tap.setOnClickListener { onTap() }
        tap.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        view = a.col(info, score, tap)
    }

    private fun onTap() {
        if (over) return
        mine++
        a.send("C:$mine")
        refresh()
        if (mine >= goal) {
            a.send("WIN")
            finish("You win!")
        }
    }

    private fun refresh() {
        score.text = "You $mine  |  Friend $theirs"
    }

    private fun finish(text: String) {
        over = true
        info.text = text
        tap.text = "Back to menu"
        tap.textSize = 24f
        tap.setOnClickListener {
            a.send("MENU")
            a.menu()
        }
    }

    override fun onMessage(m: String) {
        if (m.startsWith("C:")) {
            theirs = m.substring(2).toIntOrNull() ?: theirs
            refresh()
        } else if (m == "WIN" && !over) {
            finish("Your friend wins!")
        }
    }
}

// =====================================================================
// GAME 2: TIC-TAC-TOE (host = X and goes first)
// =====================================================================
class TicTacToe(private val a: MainActivity) : Game {
    private val lines = listOf(
        intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8),
        intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8),
        intArrayOf(0, 4, 8), intArrayOf(2, 4, 6)
    )
    private val board = CharArray(9) { ' ' }
    private val me: Char = if (a.isHost) 'X' else 'O'
    private var turn = 'X'
    private var over = false
    private val status = a.txt("", 22f)
    private val cells = Array(9) { i ->
        val b = Button(a)
        b.textSize = 36f
        b.setOnClickListener { tryMove(i) }
        b
    }
    override val view: View

    init {
        val grid = GridLayout(a)
        grid.columnCount = 3
        for (c in cells) {
            val lp = GridLayout.LayoutParams()
            lp.width = a.dp(96)
            lp.height = a.dp(96)
            lp.setMargins(a.dp(4), a.dp(4), a.dp(4), a.dp(4))
            grid.addView(c, lp)
        }
        view = a.col(status, grid, a.btn("Back to menu") {
            a.send("MENU")
            a.menu()
        })
        refresh()
    }

    private fun tryMove(i: Int) {
        if (over || turn != me || board[i] != ' ') return
        place(i, me)
        a.send("M:$i")
    }

    private fun place(i: Int, p: Char) {
        if (i !in 0..8 || board[i] != ' ' || over) return
        board[i] = p
        cells[i].text = p.toString()
        val won = lines.any { l -> l.all { board[it] == p } }
        if (won) {
            over = true
            status.text = if (p == me) "You win!" else "Your friend wins!"
        } else if (board.none { it == ' ' }) {
            over = true
            status.text = "It's a draw"
        } else {
            turn = if (p == 'X') 'O' else 'X'
            refresh()
        }
    }

    private fun refresh() {
        status.text = if (turn == me) "Your turn ($me)" else "Friend's turn"
    }

    override fun onMessage(m: String) {
        if (m.startsWith("M:")) {
            val i = m.substring(2).toIntOrNull() ?: return
            place(i, if (me == 'X') 'O' else 'X')
        }
    }
}

// =====================================================================
// GAME 3: PONG (host runs the physics, guest sends paddle position)
// =====================================================================
class Pong(a: MainActivity) : Game {
    private val v = PongView(a, a.isHost, { a.send(it) }, {
        a.send("MENU")
        a.menu()
    })
    override val view: View = v
    override fun onMessage(m: String) {
        v.onMsg(m)
    }
}

class PongView(
    ctx: Context,
    private val host: Boolean,
    private val send: (String) -> Unit,
    private val onEnd: () -> Unit
) : View(ctx) {

    // All positions are 0..1 in the HOST's frame of reference.
    // Host paddle is at the bottom (y = 0.93), guest paddle at the top (y = 0.07).
    // The guest's screen is drawn flipped so its own paddle is also at the bottom.
    private var bx = 0.5f
    private var by = 0.5f
    private var vx = 0.3f
    private var vy = 0.55f
    private var hp = 0.5f
    private var gp = 0.5f
    private var hs = 0
    private var gs = 0
    private var over = false
    private val winScore = 5
    private var last = 0L
    private var lastSend = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun onMsg(m: String) {
        if (host && m.startsWith("G:")) {
            val x = m.substring(2).toFloatOrNull()
            if (x != null) gp = x.coerceIn(0f, 1f)
        } else if (!host && m.startsWith("S:")) {
            val p = m.substring(2).split(",")
            if (p.size >= 6) {
                bx = p[0].toFloatOrNull() ?: bx
                by = p[1].toFloatOrNull() ?: by
                hp = p[2].toFloatOrNull() ?: hp
                hs = p[3].toIntOrNull() ?: hs
                gs = p[4].toIntOrNull() ?: gs
                over = p[5] == "1"
            }
        }
    }

    private fun resetBall(dir: Float) {
        bx = 0.5f
        by = 0.5f
        vx = if (Random.nextBoolean()) 0.3f else -0.3f
        vy = 0.55f * dir
    }

    private fun step(dt: Float) {
        bx += vx * dt
        by += vy * dt
        if (bx < 0.02f) {
            bx = 0.02f
            vx = abs(vx)
        } else if (bx > 0.98f) {
            bx = 0.98f
            vx = -abs(vx)
        }
        val half = 0.14f
        if (vy > 0f && by >= 0.88f && by <= 0.97f && abs(bx - hp) <= half) {
            vy = -abs(vy) * 1.06f
            vx += (bx - hp) * 1.2f
        }
        if (vy < 0f && by <= 0.12f && by >= 0.03f && abs(bx - gp) <= half) {
            vy = abs(vy) * 1.06f
            vx += (bx - gp) * 1.2f
        }
        vx = vx.coerceIn(-1.2f, 1.2f)
        vy = vy.coerceIn(-1.4f, 1.4f)
        if (by > 1f) {
            gs++
            resetBall(-1f)
        } else if (by < 0f) {
            hs++
            resetBall(1f)
        }
        if (hs >= winScore || gs >= winScore) over = true
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val now = System.nanoTime()
        val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
        last = now

        if (host && !over) step(dt)
        if (now - lastSend > 33_000_000L) {
            lastSend = now
            if (host) {
                send("S:$bx,$by,$hp,$hs,$gs,${if (over) 1 else 0}")
            } else {
                send("G:$gp")
            }
        }

        val w = width.toFloat()
        val h = height.toFloat()
        fun fx(x: Float): Float = (if (host) x else 1f - x) * w
        fun fy(y: Float): Float = (if (host) y else 1f - y) * h

        c.drawColor(Color.rgb(20, 24, 50))
        paint.color = Color.argb(60, 255, 255, 255)
        c.drawRect(0f, h / 2f - 2f, w, h / 2f + 2f, paint)

        val pw = 0.28f * w
        val ph = 0.02f * h
        paint.color = Color.WHITE
        c.drawRect(fx(hp) - pw / 2f, fy(0.93f) - ph / 2f, fx(hp) + pw / 2f, fy(0.93f) + ph / 2f, paint)
        c.drawRect(fx(gp) - pw / 2f, fy(0.07f) - ph / 2f, fx(gp) + pw / 2f, fy(0.07f) + ph / 2f, paint)

        paint.color = Color.YELLOW
        c.drawCircle(fx(bx), fy(by), 0.025f * w, paint)

        val myScore = if (host) hs else gs
        val theirScore = if (host) gs else hs
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 0.06f * w
        c.drawText("Friend: $theirScore", w / 2f, h * 0.45f, paint)
        c.drawText("You: $myScore", w / 2f, h * 0.57f, paint)

        if (over) {
            val iWon = myScore > theirScore
            paint.textSize = 0.1f * w
            c.drawText(if (iWon) "You win!" else "You lose", w / 2f, h * 0.30f, paint)
            paint.textSize = 0.05f * w
            c.drawText("Tap to go back", w / 2f, h * 0.36f, paint)
        }
        postInvalidateOnAnimation()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (over) {
            if (e.action == MotionEvent.ACTION_UP) onEnd()
            return true
        }
        if (width > 0) {
            val x = (e.x / width).coerceIn(0f, 1f)
            if (host) hp = x else gp = 1f - x
        }
        return true
    }
}

// =====================================================================
// GAME 4: QUIZ DUEL (same questions on both phones, compare scores)
// =====================================================================
class Quiz(private val a: MainActivity) : Game {
    private class Q(val q: String, val o: List<String>, val ans: Int)

    private val qs = listOf(
        Q("What is the capital of Australia?", listOf("Canberra", "Sydney", "Melbourne", "Perth"), 0),
        Q("How many continents are there?", listOf("5", "6", "7", "8"), 2),
        Q("Which planet is the biggest?", listOf("Mars", "Jupiter", "Saturn", "Earth"), 1),
        Q("What is 12 x 12?", listOf("124", "132", "144", "154"), 2),
        Q("Chemical formula of water?", listOf("CO2", "O2", "HO", "H2O"), 3)
    )
    private var i = 0
    private var score = 0
    private var myDone = false
    private var theirs: Int? = null
    private val box: LinearLayout = a.col()
    override val view: View = box

    init {
        show()
    }

    private fun show() {
        box.removeAllViews()
        if (i >= qs.size) {
            result()
            return
        }
        val q = qs[i]
        box.addView(a.txt("Question ${i + 1} of ${qs.size}", 16f))
        box.addView(a.txt(q.q, 24f))
        q.o.forEachIndexed { idx, s ->
            box.addView(a.btn(s) {
                if (idx == q.ans) score++
                i++
                if (i >= qs.size) {
                    myDone = true
                    a.send("Z:$score")
                }
                show()
            })
        }
    }

    private fun result() {
        box.removeAllViews()
        box.addView(a.txt("You scored $score / ${qs.size}", 26f))
        val t = theirs
        if (t == null) {
            box.addView(a.txt("Waiting for your friend to finish...", 18f))
        } else {
            val verdict = when {
                score > t -> "You win!"
                score < t -> "Your friend wins!"
                else -> "It's a tie"
            }
            box.addView(a.txt("$verdict  (Friend: $t)", 22f))
        }
        box.addView(a.btn("Back to menu") {
            a.send("MENU")
            a.menu()
        })
    }

    override fun onMessage(m: String) {
        if (m.startsWith("Z:")) {
            theirs = m.substring(2).toIntOrNull()
            if (myDone) result()
        }
    }
}
