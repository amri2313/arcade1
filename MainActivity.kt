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
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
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

    private val gameList = listOf(
        "tap" to "Tap Race",
        "ttt" to "Tic-Tac-Toe",
        "c4" to "Connect 4",
        "gomoku" to "Gomoku (5 in a row)",
        "rps" to "Rock Paper Scissors",
        "memory" to "Memory Match",
        "reaction" to "Reaction Duel",
        "sticks" to "Sticks (Nim)",
        "math" to "Math Race",
        "whack" to "Whack-a-Mole",
        "guess" to "Guess the Number",
        "imposter" to "Imposter (fake word)",
        "hide2" to "Hide & Seek: Open World",
        "pool8" to "8-Ball Pool",
        "archery" to "Archery",
        "golf" to "Mini Golf",
        "parkour" to "Parkour: 20 Levels",
        "arena" to "1v1 Blaster Arena",
        "race" to "Turbo Kart Racing",
        "pong" to "Pong",
        "quiz" to "Quiz Duel"
    )

    fun backBtn(): Button = btn("Back to menu") {
        send("MENU")
        menu()
    }

    fun menu() {
        current = null
        val box = col(
            txt("Connected!", 28f),
            txt("Pick a game. It starts on both phones.", 16f)
        )
        for ((id, name) in gameList) {
            box.addView(btn(name) { pick(id) })
        }
        box.addView(btn("Disconnect") { home("") })
        val sv = ScrollView(this)
        sv.isFillViewport = true
        sv.setBackgroundColor(Color.rgb(27, 31, 59))
        sv.addView(box)
        setContentView(sv)
    }

    private fun pick(g: String) {
        send("START:$g")
        launch(g)
    }

    private fun launch(g: String) {
        val game: Game = when (g) {
            "tap" -> TapRace(this)
            "ttt" -> TicTacToe(this)
            "c4" -> GridGame(this, 6, 7, 4, true, 42)
            "gomoku" -> GridGame(this, 8, 8, 5, false, 36)
            "rps" -> RockPaper(this)
            "memory" -> Memory(this)
            "reaction" -> Reaction(this)
            "sticks" -> Sticks(this)
            "math" -> MathRace(this)
            "whack" -> Whack(this)
            "guess" -> GuessNumber(this)
            "imposter" -> Imposter(this)
            "hide2" -> OpenWorldHideSeek(this)
            "pool8" -> ArcadeMiniGame(this, "pool")
            "archery" -> ArcadeMiniGame(this, "archery")
            "golf" -> ArcadeMiniGame(this, "golf")
            "parkour" -> ArcadeMiniGame(this, "parkour")
            "arena" -> ArcadeMiniGame(this, "arena")
            "race" -> ArcadeMiniGame(this, "race")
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

// =====================================================================
// SHARED HELPERS FOR THE NEW GAMES
// =====================================================================
fun gridCell(a: MainActivity, sizeDp: Int, marginDp: Int, onClick: () -> Unit): TextView {
    val t = TextView(a)
    t.gravity = Gravity.CENTER
    t.textSize = 24f
    t.setTextColor(Color.WHITE)
    t.setBackgroundColor(Color.rgb(50, 56, 100))
    t.setOnClickListener { onClick() }
    val lp = GridLayout.LayoutParams()
    lp.width = a.dp(sizeDp)
    lp.height = a.dp(sizeDp)
    lp.setMargins(a.dp(marginDp), a.dp(marginDp), a.dp(marginDp), a.dp(marginDp))
    t.layoutParams = lp
    return t
}

fun pieceColor(p: Int): Int = when (p) {
    1 -> Color.rgb(230, 60, 60)
    2 -> Color.rgb(240, 200, 40)
    else -> Color.rgb(50, 56, 100)
}

fun inRow(b: IntArray, rows: Int, cols: Int, r: Int, c: Int, p: Int, need: Int): Boolean {
    val dirs = listOf(intArrayOf(0, 1), intArrayOf(1, 0), intArrayOf(1, 1), intArrayOf(1, -1))
    for (d in dirs) {
        var n = 1
        for (s in intArrayOf(1, -1)) {
            var rr = r + d[0] * s
            var cc = c + d[1] * s
            while (rr in 0 until rows && cc in 0 until cols && b[rr * cols + cc] == p) {
                n++
                rr += d[0] * s
                cc += d[1] * s
            }
        }
        if (n >= need) return true
    }
    return false
}

// A game where the host picks a random seed and both phones build the same
// random content from it (cards, questions, mole positions...).
abstract class SeededGame(protected val a: MainActivity) : Game {
    private var seed: Long? = null

    protected fun startHandshake() {
        if (a.isHost) {
            val s = Random.nextLong()
            seed = s
            a.send("SEED:$s")
            onSeed(s)
        } else {
            a.send("NEED")
        }
    }

    protected abstract fun onSeed(seed: Long)

    protected open fun onGameMessage(m: String) {}

    final override fun onMessage(m: String) {
        if (m.startsWith("SEED:")) {
            if (!a.isHost && seed == null) {
                val s = m.substring(5).toLongOrNull() ?: return
                seed = s
                onSeed(s)
            }
        } else if (m == "NEED") {
            val s = seed
            if (a.isHost && s != null) a.send("SEED:$s")
        } else {
            onGameMessage(m)
        }
    }
}

// =====================================================================
// CONNECT 4 and GOMOKU (same engine)
// =====================================================================
class GridGame(
    private val a: MainActivity,
    private val rows: Int,
    private val cols: Int,
    private val need: Int,
    private val gravity: Boolean,
    cellDp: Int
) : Game {
    private val board = IntArray(rows * cols)
    private val me = if (a.isHost) 1 else 2
    private val colorName = if (a.isHost) "red" else "yellow"
    private var turn = 1
    private var over = false
    private val status = a.txt("", 20f)
    private val cells = Array(rows * cols) { i -> gridCell(a, cellDp, 1) { tryMove(i) } }
    override val view: View

    init {
        val grid = GridLayout(a)
        grid.columnCount = cols
        for (c in cells) grid.addView(c)
        view = a.col(status, grid, a.backBtn())
        refresh()
    }

    private fun tryMove(i: Int) {
        if (over || turn != me) return
        val x = if (gravity) i % cols else i
        if (place(x, me)) a.send("M:$x")
    }

    private fun target(x: Int): Int {
        if (gravity) {
            if (x !in 0 until cols) return -1
            var r = rows - 1
            while (r >= 0 && board[r * cols + x] != 0) r--
            return if (r < 0) -1 else r * cols + x
        }
        return if (x in 0 until rows * cols && board[x] == 0) x else -1
    }

    private fun place(x: Int, p: Int): Boolean {
        if (over) return false
        val idx = target(x)
        if (idx < 0) return false
        board[idx] = p
        cells[idx].setBackgroundColor(pieceColor(p))
        if (inRow(board, rows, cols, idx / cols, idx % cols, p, need)) {
            over = true
            status.text = if (p == me) "You win!" else "Your friend wins!"
        } else if (board.none { it == 0 }) {
            over = true
            status.text = "It's a draw"
        } else {
            turn = if (p == 1) 2 else 1
            refresh()
        }
        return true
    }

    private fun refresh() {
        status.text = if (turn == me) "Your turn ($colorName)" else "Friend's turn"
    }

    override fun onMessage(m: String) {
        if (m.startsWith("M:")) {
            val x = m.substring(2).toIntOrNull() ?: return
            place(x, if (me == 1) 2 else 1)
        }
    }
}

// =====================================================================
// ROCK PAPER SCISSORS (first to 3)
// =====================================================================
class RockPaper(private val a: MainActivity) : Game {
    private val names = listOf("Rock", "Paper", "Scissors")
    private val goal = 3
    private var round = 1
    private var mine: Int? = null
    private val theirs = mutableMapOf<Int, Int>()
    private var canPick = true
    private var over = false
    private var sm = 0
    private var st = 0
    private val info = a.txt("First to $goal wins. Pick one!", 20f)
    private val result = a.txt("", 20f)
    private val box: LinearLayout = a.col()
    override val view: View = box

    init {
        box.addView(info)
        names.forEachIndexed { i, n -> box.addView(a.btn(n) { choose(i) }) }
        box.addView(result)
        box.addView(a.backBtn())
    }

    private fun choose(i: Int) {
        if (!canPick || mine != null || over) return
        mine = i
        a.send("R:$round,$i")
        result.text = "You picked ${names[i]}. Waiting for friend..."
        check()
    }

    private fun check() {
        val m = mine ?: return
        val t = theirs[round] ?: return
        val d = (m - t + 3) % 3
        val line = when (d) {
            0 -> "Tie!"
            1 -> {
                sm++
                "You win this round!"
            }
            else -> {
                st++
                "Friend wins this round"
            }
        }
        var text = "You: ${names[m]}   Friend: ${names[t]}\n$line\nScore  You $sm | Friend $st"
        if (sm >= goal || st >= goal) {
            over = true
            text += if (sm >= goal) "\n\nYOU WIN THE GAME!" else "\n\nFriend wins the game"
            result.text = text
            return
        }
        result.text = text
        mine = null
        round++
        canPick = false
        box.postDelayed({ canPick = true }, 1500)
    }

    override fun onMessage(m: String) {
        if (m.startsWith("R:")) {
            val p = m.substring(2).split(",")
            val r = p.getOrNull(0)?.toIntOrNull() ?: return
            val c = p.getOrNull(1)?.toIntOrNull() ?: return
            theirs[r] = c
            check()
        }
    }
}

// =====================================================================
// MEMORY MATCH (take turns, same shuffled cards on both phones)
// =====================================================================
class Memory(a: MainActivity) : SeededGame(a) {
    private val symbols = listOf("🐶", "🐱", "🦊", "🐸", "🐵", "🦁", "🐼", "🐧")
    private var deck: IntArray? = null
    private val me = if (a.isHost) 0 else 1
    private var turn = 0
    private val score = intArrayOf(0, 0)
    private val up = mutableListOf<Int>()
    private val done = BooleanArray(16)
    private var busy = false
    private val status = a.txt("Setting up...", 20f)
    private val cards = Array(16) { i -> gridCell(a, 70, 2) { tap(i) } }
    override val view: View

    init {
        val grid = GridLayout(a)
        grid.columnCount = 4
        for (c in cards) grid.addView(c)
        view = a.col(status, grid, a.backBtn())
        startHandshake()
    }

    override fun onSeed(seed: Long) {
        deck = (0..7).flatMap { listOf(it, it) }.shuffled(Random(seed)).toIntArray()
        refresh()
    }

    private fun refresh() {
        val head = if (deck == null) "Setting up..." else if (turn == me) "Your turn" else "Friend's turn"
        status.text = "$head   (You ${score[me]} | Friend ${score[1 - me]})"
    }

    private fun tap(i: Int) {
        if (deck == null || busy || turn != me || done[i] || i in up) return
        a.send("F:$i")
        flip(i)
    }

    private fun flip(i: Int) {
        val d = deck ?: return
        up.add(i)
        cards[i].text = symbols[d[i]]
        if (up.size < 2) return
        busy = true
        val x = up[0]
        val y = up[1]
        if (d[x] == d[y]) {
            done[x] = true
            done[y] = true
            cards[x].setBackgroundColor(Color.rgb(40, 120, 70))
            cards[y].setBackgroundColor(Color.rgb(40, 120, 70))
            score[turn]++
            up.clear()
            busy = false
            if (done.all { it }) {
                val mine = score[me]
                val theirs = score[1 - me]
                status.text = if (mine > theirs) "You win! $mine - $theirs" else if (mine < theirs) "Friend wins! $theirs - $mine" else "It's a tie! $mine - $theirs"
            } else {
                refresh()
            }
        } else {
            cards[0].postDelayed({
                cards[x].text = ""
                cards[y].text = ""
                up.clear()
                turn = 1 - turn
                busy = false
                refresh()
            }, 1000)
        }
    }

    private fun incoming(i: Int) {
        if (busy) {
            cards[0].postDelayed({ incoming(i) }, 100)
            return
        }
        if (i in 0..15 && !done[i] && i !in up) flip(i)
    }

    override fun onGameMessage(m: String) {
        if (m.startsWith("F:")) {
            val i = m.substring(2).toIntOrNull() ?: return
            incoming(i)
        }
    }
}

// =====================================================================
// REACTION DUEL (5 rounds, fastest tap on GREEN wins the round)
// =====================================================================
class Reaction(private val a: MainActivity) : Game {
    private val total = 5
    private var round = 0
    private var phase = 0 // 1 = waiting for green, 2 = green, 3 = tapped, 4 = finished
    private var greenAt = 0L
    private var myMs: Int? = null
    private val theirMs = mutableMapOf<Int, Int>()
    private val resolved = mutableSetOf<Int>()
    private var sm = 0
    private var st = 0
    private val info = a.txt("Get ready...", 22f)
    private val score = a.txt("You 0  |  Friend 0", 18f)
    private val panel = Button(a)
    override val view: View

    init {
        panel.textSize = 28f
        panel.setTextColor(Color.WHITE)
        panel.setBackgroundColor(Color.rgb(90, 90, 120))
        panel.text = "Get ready..."
        panel.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        panel.setOnClickListener { onTap() }
        view = a.col(info, score, panel)
        if (a.isHost) panel.postDelayed({ startRound(1) }, 2000)
    }

    private fun startRound(r: Int) {
        val delay = Random.nextInt(1500, 4500)
        a.send("G:$r,$delay")
        begin(r, delay)
    }

    private fun begin(r: Int, delay: Int) {
        round = r
        myMs = null
        phase = 1
        info.text = "Round $r of $total"
        panel.setBackgroundColor(Color.rgb(200, 50, 50))
        panel.text = "Wait for GREEN..."
        panel.postDelayed({
            if (round == r && phase == 1) {
                phase = 2
                greenAt = SystemClock.elapsedRealtime()
                panel.setBackgroundColor(Color.rgb(40, 180, 80))
                panel.text = "TAP NOW!"
            }
        }, delay.toLong())
    }

    private fun onTap() {
        if (phase == 1) {
            record(9999, "Too early!")
        } else if (phase == 2) {
            val ms = (SystemClock.elapsedRealtime() - greenAt).toInt()
            record(ms, "$ms ms")
        } else if (phase == 4) {
            a.send("MENU")
            a.menu()
        }
    }

    private fun record(ms: Int, label: String) {
        phase = 3
        myMs = ms
        panel.setBackgroundColor(Color.rgb(90, 90, 120))
        panel.text = label
        a.send("T:$round,$ms")
        check()
    }

    private fun show(ms: Int): String = if (ms >= 9999) "too early" else "$ms ms"

    private fun check() {
        val m = myMs ?: return
        val t = theirMs[round] ?: return
        if (!resolved.add(round)) return
        val msg = if (m < t) {
            sm++
            "You win the round!"
        } else if (m > t) {
            st++
            "Friend wins the round"
        } else {
            "Tie"
        }
        info.text = "You: ${show(m)} | Friend: ${show(t)}\n$msg"
        score.text = "You $sm  |  Friend $st"
        if (round >= total) {
            phase = 4
            info.text = info.text.toString() + "\n\n" + (if (sm > st) "YOU WIN THE MATCH!" else if (sm < st) "Friend wins the match" else "The match is a tie")
            panel.text = "Back to menu"
        } else if (a.isHost) {
            val next = round + 1
            panel.postDelayed({ startRound(next) }, 2500)
        }
    }

    override fun onMessage(m: String) {
        if (m.startsWith("G:") && !a.isHost) {
            val p = m.substring(2).split(",")
            val r = p.getOrNull(0)?.toIntOrNull() ?: return
            val d = p.getOrNull(1)?.toIntOrNull() ?: return
            begin(r, d)
        } else if (m.startsWith("T:")) {
            val p = m.substring(2).split(",")
            val r = p.getOrNull(0)?.toIntOrNull() ?: return
            val ms = p.getOrNull(1)?.toIntOrNull() ?: return
            theirMs[r] = ms
            check()
        }
    }
}

// =====================================================================
// STICKS / NIM (take 1-3, whoever takes the last stick loses)
// =====================================================================
class Sticks(private val a: MainActivity) : Game {
    private var left = 21
    private var turn = 0
    private val me = if (a.isHost) 0 else 1
    private var over = false
    private val status = a.txt("", 22f)
    private val pile = a.txt("", 28f)
    private val takeBtns = (1..3).map { k -> a.btn("Take $k") { take(k) } }
    override val view: View

    init {
        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        for (b in takeBtns) row.addView(b)
        view = a.col(
            a.txt("Take 1 to 3 sticks.\nWhoever takes the LAST stick loses!", 16f),
            status, pile, row, a.backBtn()
        )
        refresh()
    }

    private fun refresh() {
        pile.text = "| ".repeat(left).trim() + "\n($left left)"
        status.text = if (turn == me) "Your turn" else "Friend's turn"
        takeBtns.forEachIndexed { idx, b -> b.isEnabled = turn == me && !over && idx + 1 <= left }
    }

    private fun take(k: Int) {
        if (over || turn != me || k > left) return
        a.send("N:$k")
        applyTake(k)
    }

    private fun applyTake(k: Int) {
        if (over || k !in 1..3 || k > left) return
        left -= k
        if (left <= 0) {
            over = true
            pile.text = "0 left"
            status.text = if (turn == me) "You took the last stick. You lose!" else "Friend took the last stick. You win!"
            takeBtns.forEach { it.isEnabled = false }
        } else {
            turn = 1 - turn
            refresh()
        }
    }

    override fun onMessage(m: String) {
        if (m.startsWith("N:")) {
            val k = m.substring(2).toIntOrNull() ?: return
            applyTake(k)
        }
    }
}

// =====================================================================
// MATH RACE (same 10 questions, most correct wins, faster breaks a tie)
// =====================================================================
class MathRace(a: MainActivity) : SeededGame(a) {
    private class MQ(val text: String, val opts: List<Int>, val ans: Int)

    private var qs: List<MQ> = emptyList()
    private var i = 0
    private var correct = 0
    private var startAt = 0L
    private var myMs = 0L
    private var finished = false
    private var theirCorrect: Int? = null
    private var theirMs = 0L
    private val box: LinearLayout = a.col(a.txt("Setting up...", 20f))
    override val view: View = box

    init {
        startHandshake()
    }

    private fun gen(seed: Long): List<MQ> {
        val r = Random(seed)
        return (1..10).map {
            val x = r.nextInt(2, 13)
            val y = r.nextInt(2, 13)
            val kind = r.nextInt(3)
            val text = when (kind) {
                0 -> "$x + $y"
                1 -> "${x + y} - $y"
                else -> "$x x $y"
            }
            val ans = when (kind) {
                0 -> x + y
                1 -> x
                else -> x * y
            }
            val opts = mutableSetOf(ans)
            while (opts.size < 4) {
                val d = r.nextInt(1, 8) * (if (r.nextBoolean()) 1 else -1)
                val v = ans + d
                if (v > 0) opts.add(v)
            }
            val list = opts.toList().shuffled(r)
            MQ("$text = ?", list, list.indexOf(ans))
        }
    }

    override fun onSeed(seed: Long) {
        qs = gen(seed)
        startAt = SystemClock.elapsedRealtime()
        show()
    }

    private fun show() {
        box.removeAllViews()
        if (i >= qs.size) {
            finished = true
            myMs = SystemClock.elapsedRealtime() - startAt
            a.send("Z:$correct,$myMs")
            result()
            return
        }
        val q = qs[i]
        box.addView(a.txt("Question ${i + 1} of ${qs.size}", 16f))
        box.addView(a.txt(q.text, 36f))
        for ((idx, v) in q.opts.withIndex()) {
            box.addView(a.btn("$v") {
                if (idx == q.ans) correct++
                i++
                show()
            })
        }
    }

    private fun result() {
        box.removeAllViews()
        box.addView(a.txt("You: $correct / ${qs.size} in ${(myMs / 100) / 10.0}s", 22f))
        val tc = theirCorrect
        if (tc == null) {
            box.addView(a.txt("Waiting for your friend to finish...", 18f))
        } else {
            val iWin = correct > tc || (correct == tc && myMs < theirMs)
            val tie = correct == tc && myMs == theirMs
            box.addView(a.txt("Friend: $tc / ${qs.size} in ${(theirMs / 100) / 10.0}s", 22f))
            box.addView(a.txt(if (tie) "It's a tie!" else if (iWin) "You win!" else "Friend wins!", 28f))
        }
        box.addView(a.backBtn())
    }

    override fun onGameMessage(m: String) {
        if (m.startsWith("Z:")) {
            val p = m.substring(2).split(",")
            val c = p.getOrNull(0)?.toIntOrNull() ?: return
            val ms = p.getOrNull(1)?.toLongOrNull() ?: return
            theirCorrect = c
            theirMs = ms
            if (finished) result()
        }
    }
}

// =====================================================================
// WHACK-A-MOLE (same mole spots on both phones, most hits wins)
// =====================================================================
class Whack(a: MainActivity) : SeededGame(a) {
    private val total = 20
    private var seq = IntArray(0)
    private var active = -1
    private var hitDone = false
    private var hits = 0
    private var theirs: Int? = null
    private var myDone = false
    private val status = a.txt("Setting up...", 22f)
    private val cells = Array(9) { i -> gridCell(a, 90, 4) { hit(i) } }
    override val view: View

    init {
        val grid = GridLayout(a)
        grid.columnCount = 3
        for (c in cells) {
            c.textSize = 36f
            grid.addView(c)
        }
        view = a.col(status, grid, a.backBtn())
        startHandshake()
    }

    override fun onSeed(seed: Long) {
        val r = Random(seed)
        seq = IntArray(total) { r.nextInt(9) }
        status.text = "Go! Tap the moles!"
        next(0)
    }

    private fun next(i: Int) {
        if (i >= total) {
            finish()
            return
        }
        val c = seq[i]
        active = c
        hitDone = false
        cells[c].text = "🐹"
        cells[0].postDelayed({
            cells[c].text = ""
            active = -1
            cells[0].postDelayed({ next(i + 1) }, 150)
        }, 650)
    }

    private fun hit(i: Int) {
        if (i == active && !hitDone) {
            hitDone = true
            hits++
            cells[i].text = "💥"
            status.text = "Hits: $hits"
        }
    }

    private fun finish() {
        myDone = true
        a.send("Z:$hits")
        showResult()
    }

    private fun showResult() {
        val t = theirs
        val line = if (t == null) {
            "Waiting for your friend..."
        } else if (hits > t) {
            "Friend: $t\nYou win!"
        } else if (hits < t) {
            "Friend: $t\nFriend wins!"
        } else {
            "Friend: $t\nIt's a tie!"
        }
        status.text = "You: $hits hits\n$line"
    }

    override fun onGameMessage(m: String) {
        if (m.startsWith("Z:")) {
            theirs = m.substring(2).toIntOrNull() ?: return
            if (myDone) showResult()
        }
    }
}

// =====================================================================
// GUESS THE NUMBER (both race to find the same secret, 1 to 100)
// =====================================================================
class GuessNumber(a: MainActivity) : SeededGame(a) {
    private var secret = 0
    private var tries = 0
    private var over = false
    private val status = a.txt("Setting up...", 22f)
    private val input = EditText(a)
    override val view: View

    init {
        input.inputType = InputType.TYPE_CLASS_NUMBER
        input.hint = "1 to 100"
        input.setTextColor(Color.WHITE)
        input.setHintTextColor(Color.GRAY)
        input.gravity = Gravity.CENTER
        input.textSize = 28f
        view = a.col(
            a.txt("I'm thinking of a number from 1 to 100.\nFirst one to find it wins!", 18f),
            status, input, a.btn("Guess") { guess() }, a.backBtn()
        )
        startHandshake()
    }

    override fun onSeed(seed: Long) {
        secret = Random(seed).nextInt(1, 101)
        status.text = "Make your first guess!"
    }

    private fun guess() {
        if (secret == 0 || over) return
        val g = input.text.toString().toIntOrNull()
        if (g == null || g !in 1..100) {
            status.text = "Type a number from 1 to 100"
            return
        }
        tries++
        input.setText("")
        if (g == secret) {
            over = true
            a.send("WIN")
            status.text = "You found it in $tries guesses! You win!"
        } else if (g < secret) {
            status.text = "$g is too LOW  (guesses: $tries)"
        } else {
            status.text = "$g is too HIGH  (guesses: $tries)"
        }
    }

    override fun onGameMessage(m: String) {
        if (m == "WIN" && !over) {
            over = true
            status.text = "Your friend found it first! It was $secret."
        }
    }
}

// =====================================================================
// IMPOSTER (4 rounds). Each phone gets a secret word from the same category.
// Sometimes both words are the SAME, sometimes one phone secretly got a
// DIFFERENT word (that player is the imposter, but they don't know it!).
// Give 2 one-word clues, then vote: same word, or who is the imposter?
// =====================================================================
class Imposter(a: MainActivity) : SeededGame(a) {
    private class RD(val category: String, val hostWord: String, val guestWord: String, val mode: Int)

    private val sets = listOf(
        "Animals" to listOf("Dog", "Wolf", "Fox", "Cat", "Lion", "Tiger"),
        "Fruits" to listOf("Apple", "Pear", "Peach", "Plum", "Mango", "Banana"),
        "Foods" to listOf("Pizza", "Burger", "Pasta", "Taco", "Sushi", "Fries"),
        "Water places" to listOf("Beach", "Pool", "Lake", "River", "Ocean", "Pond"),
        "Jobs" to listOf("Doctor", "Nurse", "Teacher", "Chef", "Pilot", "Driver"),
        "Sports" to listOf("Soccer", "Tennis", "Golf", "Boxing", "Rugby", "Hockey"),
        "School stuff" to listOf("Pen", "Pencil", "Marker", "Ruler", "Eraser", "Notebook"),
        "Transport" to listOf("Car", "Bus", "Train", "Plane", "Boat", "Bike")
    )
    private var rounds: List<RD> = emptyList()
    private var round = 0
    private var clueIdx = 0
    private var phase = 0 // 0 = clues, 1 = vote, 2 = reveal, 3 = finished
    private val myClue = mutableMapOf<Int, String>()
    private val theirClue = mutableMapOf<Int, String>()
    private var myVote: Int? = null
    private val theirVote = mutableMapOf<Int, Int>()
    private var myScore = 0
    private var theirScore = 0
    private val box: LinearLayout = a.col(a.txt("Setting up...", 20f))
    private val scroll = ScrollView(a)
    private val input = EditText(a)
    override val view: View = scroll

    init {
        scroll.isFillViewport = true
        scroll.setBackgroundColor(Color.rgb(27, 31, 59))
        scroll.addView(box)
        input.inputType = InputType.TYPE_CLASS_TEXT
        input.hint = "one-word clue"
        input.setTextColor(Color.WHITE)
        input.setHintTextColor(Color.GRAY)
        input.gravity = Gravity.CENTER
        input.textSize = 24f
        startHandshake()
    }

    override fun onSeed(seed: Long) {
        val r = Random(seed)
        val picks = sets.shuffled(r).take(4)
        rounds = picks.map { (cat, words) ->
            val w = words.shuffled(r)
            val mode = r.nextInt(3)
            val first = w[0]
            val second = w[1]
            RD(cat, if (mode == 1) second else first, if (mode == 2) second else first, mode)
        }
        render()
    }

    private fun myWord(): String = if (a.isHost) rounds[round].hostWord else rounds[round].guestWord
    private fun friendWord(): String = if (a.isHost) rounds[round].guestWord else rounds[round].hostWord

    private fun truth(): String {
        val mode = rounds[round].mode
        return when (mode) {
            0 -> "You both had the SAME word."
            1 -> if (a.isHost) "YOU were the imposter (different word)." else "Your FRIEND was the imposter."
            else -> if (a.isHost) "Your FRIEND was the imposter." else "YOU were the imposter (different word)."
        }
    }

    private fun render() {
        box.removeAllViews()
        if (rounds.isEmpty()) {
            box.addView(a.txt("Setting up...", 20f))
            return
        }
        if (phase == 3) {
            val verdict = if (myScore > theirScore) "YOU WIN!" else if (myScore < theirScore) "Friend wins!" else "It's a tie!"
            box.addView(a.txt("Game over!", 28f))
            box.addView(a.txt("Correct votes: You $myScore - Friend $theirScore", 20f))
            box.addView(a.txt(verdict, 30f))
            box.addView(a.backBtn())
            return
        }
        val rd = rounds[round]
        box.addView(a.txt("Round ${round + 1} of ${rounds.size}   |   You $myScore - Friend $theirScore", 16f))
        box.addView(a.txt("Category: ${rd.category}", 20f))
        box.addView(a.txt("Your secret word:", 16f))
        box.addView(a.txt(myWord(), 34f))
        for (k in 0..1) {
            val mine = myClue[round * 10 + k]
            val theirs = theirClue[round * 10 + k]
            if (mine != null) {
                box.addView(a.txt("Clue ${k + 1}:  You: $mine   |   Friend: ${theirs ?: "..."}", 18f))
            }
        }
        if (phase == 0) {
            if (myClue[round * 10 + clueIdx] == null) {
                box.addView(a.txt("Type ONE word that hints at your word (don't say it!)", 16f))
                box.addView(input)
                box.addView(a.btn("Send clue") { sendClue() })
            } else {
                box.addView(a.txt("Waiting for your friend's clue...", 16f))
            }
        } else if (phase == 1) {
            box.addView(a.txt("Is your friend holding the SAME word as you?", 18f))
            if (myVote == null) {
                box.addView(a.btn("Same word") { vote(0) })
                box.addView(a.btn("I'm the imposter") { vote(1) })
                box.addView(a.btn("Friend is the imposter") { vote(2) })
            } else {
                box.addView(a.txt("Waiting for your friend's vote...", 16f))
            }
        } else {
            box.addView(a.txt("Words: You: ${myWord()}  |  Friend: ${friendWord()}", 20f))
            box.addView(a.txt(truth(), 20f))
            box.addView(a.txt("Next round starting...", 14f))
        }
        box.addView(a.backBtn())
    }

    private fun sendClue() {
        val w = input.text.toString().trim().replace(",", "")
        if (w.isEmpty() || w.contains(" ") || w.length > 20) return
        val key = round * 10 + clueIdx
        myClue[key] = w
        a.send("C:$key,$w")
        input.setText("")
        advanceClue()
        render()
    }

    private fun advanceClue() {
        if (phase != 0) return
        val key = round * 10 + clueIdx
        if (myClue[key] != null && theirClue[key] != null) {
            if (clueIdx == 1) phase = 1 else clueIdx = 1
        }
    }

    private fun vote(choice: Int) {
        val abs = when (choice) {
            0 -> 0
            1 -> if (a.isHost) 1 else 2
            else -> if (a.isHost) 2 else 1
        }
        myVote = abs
        a.send("V:$round,$abs")
        checkReveal()
        render()
    }

    private fun checkReveal() {
        val mv = myVote ?: return
        val tv = theirVote[round] ?: return
        if (phase != 1) return
        phase = 2
        val mode = rounds[round].mode
        if (mv == mode) myScore++
        if (tv == mode) theirScore++
        render()
        box.postDelayed({ nextRound() }, 5000)
    }

    private fun nextRound() {
        round++
        if (round >= rounds.size) {
            round = rounds.size - 1
            phase = 3
        } else {
            phase = 0
            clueIdx = 0
            myVote = null
        }
        render()
    }

    override fun onGameMessage(m: String) {
        if (m.startsWith("C:")) {
            val p = m.substring(2).split(",", limit = 2)
            val key = p.getOrNull(0)?.toIntOrNull() ?: return
            val w = p.getOrNull(1) ?: return
            theirClue[key] = w
            advanceClue()
            render()
        } else if (m.startsWith("V:")) {
            val p = m.substring(2).split(",")
            val r = p.getOrNull(0)?.toIntOrNull() ?: return
            val v = p.getOrNull(1)?.toIntOrNull() ?: return
            theirVote[r] = v
            checkReveal()
        }
    }
}

// =====================================================================
// HIDE & SEEK (5x5 map). One phone hides, the other searches with hot/cold
// hints, then you swap. Fewer tries wins.
// =====================================================================
// =====================================================================
// OPEN-WORLD HIDE & SEEK
// Large map with named hiding spots, obstacles and two role-swapped rounds.
// =====================================================================
class OpenWorldHideSeek(private val a: MainActivity) : Game {
    private data class Spot(val name: String, val emoji: String)
    private val spots = listOf(
        Spot("Forest cabin", "🏡"), Spot("Tall tree", "🌳"), Spot("Old bus", "🚌"),
        Spot("Market stall", "🏪"), Spot("Rock cave", "🪨"), Spot("Garden shed", "🛖"),
        Spot("Water tower", "🗼"), Spot("Playground", "🛝"), Spot("Bridge", "🌉"),
        Spot("Camping tent", "⛺"), Spot("Big fountain", "⛲"), Spot("Stone ruins", "🏛️"),
        Spot("Flower field", "🌻"), Spot("Lighthouse", "🗼"), Spot("Train car", "🚃"),
        Spot("Windmill", "🌬️"), Spot("Castle wall", "🏰"), Spot("Pine grove", "🌲"),
        Spot("Harbor crates", "📦"), Spot("Greenhouse", "🪴"), Spot("Waterfall", "💧"),
        Spot("Farm barn", "🐄"), Spot("Statue", "🗿"), Spot("Beach hut", "🏖️")
    )
    private var round = 1
    private var hidden = -1
    private var tries = 0
    private var waiting = false
    private var over = false
    private val foundBy = intArrayOf(99, 99, 99)
    private val searched = mutableSetOf<Int>()
    private val status = a.txt("Choose a hiding place on the big map.", 18f)
    private val buttons = Array(spots.size) { i ->
        gridCell(a, 64, 2) { tapSpot(i) }
    }
    override val view: View

    private fun seeker() = (round == 1 && !a.isHost) || (round == 2 && a.isHost)

    init {
        val grid = GridLayout(a)
        grid.columnCount = 4
        buttons.forEachIndexed { i, b ->
            b.text = "${spots[i].emoji}\\n${spots[i].name}"
            b.textSize = 10f
            grid.addView(b)
        }
        val scroll = ScrollView(a)
        val body = a.col(
            a.txt("OPEN WORLD HIDE & SEEK", 23f),
            a.txt("24 places • forest • town • coast • ruins", 14f),
            status, grid, a.backBtn()
        )
        scroll.addView(body)
        view = scroll
        resetRound()
    }

    private fun resetRound() {
        hidden = -1
        tries = 0
        waiting = false
        over = false
        searched.clear()
        buttons.forEachIndexed { i, b ->
            b.text = "${spots[i].emoji}\\n${spots[i].name}"
            b.setBackgroundColor(Color.rgb(50, 56, 100))
            b.isEnabled = true
        }
        status.text = if (seeker()) "Find your friend! Explore all 24 places." else
            "Round $round: pick ONE place to hide."
    }

    private fun tapSpot(i: Int) {
        if (over || i !in spots.indices) return
        if (!seeker()) {
            if (hidden != -1) return
            hidden = i
            buttons[i].text = "🙈\\nHidden here"
            buttons[i].setBackgroundColor(Color.rgb(40, 120, 70))
            buttons.forEach { it.isEnabled = false }
            a.send("OH:$round,$i")
            status.text = "You are hidden at ${spots[i].name}. Waiting for the seeker..."
        } else {
            if (waiting || i in searched) return
            waiting = true
            searched.add(i)
            tries++
            buttons[i].text = "🔎\\nSearching"
            a.send("OS:$round,$i")
            status.text = "Searching ${spots[i].name}..."
        }
    }

    private fun resolveSearch(i: Int, distance: Int) {
        if (!seeker() || over) return
        waiting = false
        if (distance == 0) {
            buttons[i].text = "🎉\\nFOUND!"
            buttons[i].setBackgroundColor(Color.rgb(40, 140, 70))
            finish(tries)
        } else {
            buttons[i].text = if (distance == 1) "🔥\\nVery close" else
                if (distance <= 3) "🌤️\\nGetting warm" else "❄️\\nCold"
            buttons[i].setBackgroundColor(
                if (distance == 1) Color.rgb(180, 70, 40)
                else if (distance <= 3) Color.rgb(160, 120, 40)
                else Color.rgb(50, 90, 150)
            )
            status.text = "Clue: ${if (distance == 1) "Very close!" else if (distance <= 3) "Getting warmer" else "Far away"} • $tries searches"
        }
    }

    private fun finish(count: Int) {
        over = true
        foundBy[round] = count
        status.text = if (count >= 99) "The hider wins this round!" else "Found in $count searches!"
        if (round == 1) {
            status.postDelayed({
                round = 2
                resetRound()
            }, 2500)
        } else {
            status.postDelayed({
                val mine = if (a.isHost) foundBy[2] else foundBy[1]
                val theirs = if (a.isHost) foundBy[1] else foundBy[2]
                status.text = "MATCH COMPLETE\\nYou: ${if (mine >= 99) "not found" else "$mine searches"}\\nFriend: ${if (theirs >= 99) "not found" else "$theirs searches"}\\n" +
                    if (mine < theirs) "YOU WIN!" else if (mine > theirs) "FRIEND WINS!" else "DRAW!"
            }, 2500)
        }
    }

    override fun onMessage(m: String) {
        when {
            m.startsWith("OH:") -> {
                val p = m.substring(3).split(",")
                val r = p.getOrNull(0)?.toIntOrNull() ?: return
                if (r == round && seeker()) status.text = "Your friend is hidden. Search the map!"
            }
            m.startsWith("OS:") -> {
                val p = m.substring(3).split(",")
                val r = p.getOrNull(0)?.toIntOrNull() ?: return
                val i = p.getOrNull(1)?.toIntOrNull() ?: return
                if (r != round || hidden !in spots.indices || over || i !in spots.indices) return
                val d = kotlin.math.abs(i / 4 - hidden / 4) + kotlin.math.abs(i % 4 - hidden % 4)
                a.send("OR:$round,$i,$d")
                if (d == 0) finish(tries + 1) else status.text = "Your friend searched ${spots[i].name}..."
            }
            m.startsWith("OR:") -> {
                val p = m.substring(3).split(",")
                val r = p.getOrNull(0)?.toIntOrNull() ?: return
                val i = p.getOrNull(1)?.toIntOrNull() ?: return
                val d = p.getOrNull(2)?.toIntOrNull() ?: return
                if (r == round && i in spots.indices) resolveSearch(i, d)
            }
        }
    }
}

// =====================================================================
// MINI-GAME CANVAS: custom 2D scenes with faux-3D perspective, joystick,
// cosmetic selector and simple synchronized match state.
// "Arena" is a non-weapon tag/energy-orb duel, not a real-world combat sim.
// =====================================================================
class ArcadeMiniGame(private val a: MainActivity, private val mode: String) : Game {
    private val scene = ArcadeScene(a, mode, { a.send(it) }, { a.send("MENU"); a.menu() })
    override val view: View = scene
    override fun onMessage(m: String) = scene.onMessage(m)
}

/**
 * All-new arcade mini-game renderer.
 *
 * Arena is a fictional, non-graphic blaster/tag game using colourful energy
 * projectiles. It does not model real firearms or real-world tactics.
 * All games run locally on-device; two-phone score/state sharing uses the
 * app's existing Nearby Connections transport (no internet service).
 */
private class ArcadeScene(
    ctx: Context,
    private val mode: String,
    private val send: (String) -> Unit,
    private val back: () -> Unit
) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arenaMaps = listOf("SUNSET PARK", "CRYSTAL COVE", "ROOFTOP RUSH", "JUNGLE GARDEN")
    private val raceMaps = listOf("COASTAL CIRCUIT", "NEON CITY", "CANYON LOOP", "FOREST RUN")
    private val skins = listOf(
        Color.rgb(48, 220, 255), Color.rgb(255, 214, 65),
        Color.rgb(255, 105, 190), Color.rgb(116, 255, 132),
        Color.rgb(180, 145, 255), Color.rgb(255, 145, 75)
    )
    private val skinNames = listOf("AQUA", "SUNBEAM", "BUBBLEGUM", "LIME", "VIOLET", "TANGERINE")
    private var x = .20f
    private var y = .72f
    private var enemyX = .78f
    private var enemyY = .28f
    private var score = 0
    private var enemyScore = 0
    private var level = 1
    private var skin = 0
    private var map = 0
    private var round = 1
    private var roundsWon = 0
    private var enemyRoundsWon = 0
    private var health = 3
    private var enemyHealth = 3
    private var ammo = 6
    private var lap = 0
    private var raceProgress = 0f
    private var enemyRaceProgress = 0f
    private var speed = 0f
    private var angle = 0f
    private var power = 0f
    private var joystickX = .20f
    private var joystickY = .84f
    private var draggingAim = false
    private var draggingStick = false
    private var lastActionAt = 0L
    private var lastStateAt = 0L
    private var localShotId = 0
    private var remoteShotId = 0
    private var message = "READY!"
    private var matchOver = false
    private var actionFlash = 0
    private var drift = 0f
    private val isArena get() = mode == "arena"
    private val isRace get() = mode == "race"
    private val isParkour get() = mode == "parkour"
    private val isPool get() = mode == "pool"
    private val isArchery get() = mode == "archery"
    private val isGolf get() = mode == "golf"

    init {
        // Give each phone an opposite starting position in head-to-head games.
        if ((ctx as? MainActivity)?.isHost == false) {
            x = .78f; y = .30f
            enemyX = .20f; enemyY = .68f
        }
        post { sendState() }
    }

    private fun gameTitle() = when (mode) {
        "pool" -> "8-BALL CLUB"
        "archery" -> "ARCHERY CHALLENGE"
        "golf" -> "MINI GOLF TOUR"
        "parkour" -> "PARKOUR RUN"
        "arena" -> "BLASTER BRAWL • 1v1"
        else -> "TURBO KART RACING"
    }

    private fun mapNames() = if (isRace) raceMaps else arenaMaps
    private fun accent() = skins[skin % skins.size]

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w < 2f || h < 2f) return

        when {
            isArena -> drawArenaWorld(c, w, h)
            isRace -> drawRaceWorld(c, w, h)
            isPool -> drawPoolWorld(c, w, h)
            isArchery -> drawArcheryWorld(c, w, h)
            isGolf -> drawGolfWorld(c, w, h)
            else -> drawParkourWorld(c, w, h)
        }
        drawHeader(c, w, h)
        drawControls(c, w, h)
        if (matchOver) drawMatchOverlay(c, w, h)
        postInvalidateDelayed(40)
    }

    private fun fill(c: Canvas, color: Int, l: Float, t: Float, r: Float, b: Float) {
        p.color = color
        c.drawRect(l, t, r, b, p)
    }

    private fun circle(c: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        p.color = color
        c.drawCircle(cx, cy, radius, p)
    }

    private fun rounded(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, color: Int) {
        p.color = color
        c.drawRoundRect(l, t, r, b, radius, radius, p)
    }

    private fun text(c: Canvas, value: String, cx: Float, cy: Float, size: Float, color: Int = Color.WHITE) {
        p.color = color
        p.textSize = size
        p.textAlign = Paint.Align.CENTER
        p.typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        c.drawText(value, cx, cy, p)
    }

    private fun drawHeader(c: Canvas, w: Float, h: Float) {
        rounded(c, w*.025f, h*.018f, w*.975f, h*.145f, 24f, Color.argb(220, 17, 22, 48))
        text(c, gameTitle(), w*.5f, h*.060f, w*.048f)
        val subtitle = when {
            isArena -> "${arenaMaps[map]}   •   ROUND $round/3"
            isRace -> "${raceMaps[map]}   •   LAP ${lap.coerceAtMost(3)}/3"
            isParkour -> "LEVEL $level / 20"
            else -> "STAGE $level"
        }
        text(c, subtitle, w*.5f, h*.105f, w*.029f, Color.rgb(185, 222, 255))
        if (isArena || isRace) {
            rounded(c, w*.79f, h*.025f, w*.96f, h*.085f, 15f, Color.rgb(65, 76, 125))
            text(c, "MAP  ◀", w*.875f, h*.064f, w*.027f, Color.WHITE)
        }
        if (isArena) {
            rounded(c, w*.31f, h*.155f, w*.69f, h*.195f, 15f, Color.argb(200, 22, 28, 55))
            text(c, "YOU  $roundsWon     $enemyRoundsWon  RIVAL", w*.5f, h*.183f, w*.031f)
            drawHearts(c, w*.19f, h*.21f, health, w)
            drawHearts(c, w*.81f, h*.21f, enemyHealth, w)
        } else if (isRace) {
            text(c, "YOU  ${"%.0f".format(raceProgress*100)}%     RIVAL  ${"%.0f".format(enemyRaceProgress*100)}%",
                w*.5f, h*.18f, w*.032f)
        } else {
            text(c, "SCORE  $score", w*.5f, h*.18f, w*.034f)
        }
    }

    private fun drawHearts(c: Canvas, cx: Float, cy: Float, count: Int, w: Float) {
        for (i in 0 until 3) {
            val col = if (i < count) Color.rgb(255, 95, 125) else Color.rgb(80, 83, 105)
            circle(c, cx + (i-1)*w*.035f, cy, w*.012f, col)
        }
    }

    private fun drawArenaWorld(c: Canvas, w: Float, h: Float) {
        val bg = when (map) {
            1 -> Color.rgb(28, 71, 111)
            2 -> Color.rgb(66, 55, 104)
            3 -> Color.rgb(31, 91, 67)
            else -> Color.rgb(103, 69, 49)
        }
        fill(c, bg, 0f, 0f, w, h)
        // Coloured arena floor and decorative tile pattern.
        rounded(c, w*.055f, h*.235f, w*.945f, h*.735f, 34f, Color.rgb(42, 112, 91))
        for (row in 0..5) for (col in 0..5) {
            val tint = if ((row+col)%2==0) 22 else 0
            fill(c, Color.argb(25+tint, 220, 255, 230),
                w*(.08f+col*.14f), h*(.25f+row*.078f),
                w*(.21f+col*.14f), h*(.32f+row*.078f))
        }
        // Map-specific decorations / safe cover blocks.
        val blocks = listOf(
            listOf(.25f,.36f,.37f,.44f, .61f,.52f,.75f,.60f),
            listOf(.18f,.50f,.30f,.58f, .66f,.34f,.80f,.42f),
            listOf(.34f,.30f,.45f,.38f, .56f,.57f,.70f,.65f),
            listOf(.16f,.35f,.28f,.43f, .69f,.48f,.82f,.56f)
        )[map]
        for (i in blocks.indices step 4) {
            rounded(c, w*blocks[i], h*blocks[i+1], w*blocks[i+2], h*blocks[i+3], 12f, Color.rgb(30, 59, 69))
            rounded(c, w*(blocks[i]-.012f), h*(blocks[i+1]-.014f),
                w*(blocks[i+2]+.012f), h*(blocks[i+1]+.012f), 10f, Color.argb(90, 255, 255, 255))
        }
        // Map props.
        for (i in 0..7) {
            val px = w*(.12f + (i%4)*.25f)
            val py = h*(.30f + (i/4)*.36f)
            circle(c, px, py, w*.022f, if (map==3) Color.rgb(85,170,90) else Color.rgb(236,184,86))
            circle(c, px-w*.006f, py-h*.009f, w*.009f, Color.argb(130,255,255,255))
        }
        drawCharacter(c, w*x, h*y, w*.045f, accent(), true)
        drawCharacter(c, w*enemyX, h*enemyY, w*.045f, Color.rgb(255,105,115), false)
        if (actionFlash > 0) {
            circle(c, w*(x+(enemyX-x)*.45f), h*(y+(enemyY-y)*.45f), w*.055f,
                Color.argb(90, 100, 240, 255))
            actionFlash--
        }
        text(c, "ENERGY ARENA", w*.5f, h*.255f, w*.027f, Color.rgb(220,255,235))
    }

    private fun drawCharacter(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, local: Boolean) {
        circle(c, cx+r*.10f, cy+r*.24f, r*1.03f, Color.argb(95,0,0,0))
        circle(c, cx, cy, r, color)
        circle(c, cx-r*.22f, cy-r*.24f, r*.28f, Color.argb(100,255,255,255))
        rounded(c, cx-r*.55f, cy-r*.68f, cx+r*.55f, cy-r*.34f, r*.22f,
            if (local) Color.rgb(255,245,215) else Color.rgb(255,225,225))
        circle(c, cx-r*.18f, cy, r*.09f, Color.rgb(20,35,55))
        circle(c, cx+r*.18f, cy, r*.09f, Color.rgb(20,35,55))
        if (local) {
            // Clearly fictional toy-like energy blaster: rounded body, grip and glowing tip.
            rounded(c,cx+r*.38f,cy-r*.19f,cx+r*1.08f,cy+r*.13f,r*.12f,Color.rgb(38,48,76))
            rounded(c,cx+r*.56f,cy+r*.08f,cx+r*.78f,cy+r*.43f,r*.07f,Color.rgb(55,68,98))
            rounded(c,cx+r*.88f,cy-r*.12f,cx+r*1.30f,cy+r*.07f,r*.07f,Color.rgb(85,105,145))
            circle(c,cx+r*1.30f,cy-r*.025f,r*.12f,Color.rgb(105,245,255))
            circle(c,cx+r*1.30f,cy-r*.025f,r*.055f,Color.WHITE)
        }
    }

    private fun drawRaceWorld(c: Canvas, w: Float, h: Float) {
        val sky = when (map) {
            1 -> Color.rgb(31, 39, 95)
            2 -> Color.rgb(100, 69, 42)
            3 -> Color.rgb(37, 95, 72)
            else -> Color.rgb(60, 145, 185)
        }
        fill(c, sky, 0f, 0f, w, h)
        circle(c,w*.82f,h*.29f,w*.085f,if(map==1) Color.rgb(255,105,220) else Color.rgb(255,220,120))
        // Track with inner grass island.
        val road = Paint(Paint.ANTI_ALIAS_FLAG).apply { color=Color.rgb(48,52,68) }
        c.drawOval(w*.06f,h*.27f,w*.94f,h*.73f,road)
        road.color=Color.rgb(65,155,103)
        c.drawOval(w*.22f,h*.36f,w*.78f,h*.64f,road)
        road.color=Color.rgb(242,220,135); road.style=Paint.Style.STROKE; road.strokeWidth=w*.008f
        c.drawOval(w*.06f,h*.27f,w*.94f,h*.73f,road)
        road.style=Paint.Style.FILL
        // Dashed lane markers.
        p.color=Color.WHITE; p.strokeWidth=w*.005f
        for (i in 0..11) {
            val xx=w*(.12f+i*.065f)
            c.drawLine(xx,h*.30f,xx+w*.025f,h*.30f,p)
            c.drawLine(xx,h*.70f,xx+w*.025f,h*.70f,p)
        }
        // Trackside flags and scenery.
        for (i in 0..8) {
            val xx=w*(.08f+i*.105f)
            rounded(c,xx,h*.235f,xx+w*.018f,h*.28f,4f,
                if(i%2==0) Color.WHITE else Color.rgb(255,105,105))
            circle(c,xx,h*.75f,w*.018f,if(map==3) Color.rgb(90,180,95) else Color.rgb(245,180,75))
        }
        val px = w*(.16f + (raceProgress%1f)*.67f)
        val ex = w*(.16f + (enemyRaceProgress%1f)*.67f)
        drawKart(c, px, h*.50f, w*.065f, accent(), true)
        drawKart(c, ex, h*.43f, w*.065f, Color.rgb(255,115,105), false)
        text(c,"START / FINISH",w*.16f,h*.255f,w*.023f,Color.WHITE)
    }

    private fun drawKart(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, local: Boolean) {
        rounded(c,cx-r,cy-r*.42f,cx+r,cy+r*.42f,r*.25f,Color.rgb(20,25,38))
        rounded(c,cx-r*.60f,cy-r*.58f,cx+r*.60f,cy+r*.35f,r*.22f,color)
        rounded(c,cx-r*.24f,cy-r*.42f,cx+r*.28f,cy+r*.08f,r*.12f,Color.rgb(105,190,220))
        circle(c,cx-r*.60f,cy+r*.36f,r*.20f,Color.BLACK)
        circle(c,cx+r*.60f,cy+r*.36f,r*.20f,Color.BLACK)
        circle(c,cx-r*.60f,cy+r*.36f,r*.08f,Color.LTGRAY)
        circle(c,cx+r*.60f,cy+r*.36f,r*.08f,Color.LTGRAY)
        if(local) {
            rounded(c,cx-r*.15f,cy-r*.75f,cx+r*.15f,cy-r*.55f,r*.08f,Color.WHITE)
        }
    }

    private fun drawPoolWorld(c: Canvas, w: Float, h: Float) {
        fill(c, Color.rgb(22,30,52), 0f,0f,w,h)
        rounded(c,w*.055f,h*.25f,w*.945f,h*.72f,30f,Color.rgb(113,66,34))
        rounded(c,w*.085f,h*.275f,w*.915f,h*.695f,22f,Color.rgb(18,119,91))
        for (cx in listOf(.09f,.5f,.91f)) for (cy in listOf(.28f,.69f))
            circle(c,w*cx,h*cy,w*.035f,Color.BLACK)
        val balls=listOf(Color.WHITE,Color.YELLOW,Color.RED,Color.BLUE,Color.GREEN,Color.MAGENTA,Color.CYAN,Color.BLACK)
        for(i in 0..7) drawBall(c,w*(.43f+(i%3)*.065f),h*(.43f+(i/3)*.065f),w*.026f,balls[i])
        drawBall(c,w*.25f,h*.49f,w*.027f,Color.WHITE)
        text(c,"AIM • SHOOT • CLEAR THE TABLE",w*.5f,h*.21f,w*.033f)
    }

    private fun drawBall(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        circle(c,cx+r*.18f,cy+r*.22f,r,Color.argb(90,0,0,0))
        circle(c,cx,cy,r,color)
        circle(c,cx-r*.3f,cy-r*.3f,r*.24f,Color.argb(140,255,255,255))
    }

    private fun drawArcheryWorld(c: Canvas, w: Float, h: Float) {
        fill(c,Color.rgb(75,145,178),0f,0f,w,h)
        fill(c,Color.rgb(70,139,82),0f,h*.58f,w,h)
        for(i in 0..5) {
            circle(c,w*(.10f+i*.17f),h*.52f,w*.055f,Color.rgb(44,112,63))
            rounded(c,w*(.08f+i*.17f),h*.47f,w*(.12f+i*.17f),h*.62f,8f,Color.rgb(105,75,46))
        }
        val tx=w*.79f; val ty=h*.43f
        for(i in 0..3) circle(c,tx,ty,w*(.115f-i*.023f),
            listOf(Color.WHITE,Color.RED,Color.YELLOW,Color.rgb(35,95,220))[i])
        text(c,"WIND: ${listOf("CALM","BREEZY","LIGHT","CALM")[map%4]}",w*.5f,h*.23f,w*.033f)
    }

    private fun drawGolfWorld(c: Canvas, w: Float, h: Float) {
        fill(c,Color.rgb(65,145,95),0f,0f,w,h)
        rounded(c,w*.06f,h*.26f,w*.94f,h*.72f,50f,Color.rgb(31,110,65))
        for(i in 0..3) {
            circle(c,w*(.25f+i*.18f),h*(.37f+(i%2)*.19f),w*.075f,Color.rgb(48,130,75))
        }
        circle(c,w*.80f,h*.43f,w*.04f,Color.BLACK)
        drawBall(c,w*x,h*y,w*.027f,Color.WHITE)
        text(c,"COURSE $level • HOLE ${(score%9)+1}",w*.5f,h*.22f,w*.034f)
    }

    private fun drawParkourWorld(c: Canvas, w: Float, h: Float) {
        fill(c,Color.rgb(60,105,155),0f,0f,w,h)
        circle(c,w*.82f,h*.29f,w*.08f,Color.rgb(255,221,133))
        fill(c,Color.rgb(55,125,93),0f,h*.65f,w,h)
        for(i in 0..6) {
            val px=w*(.06f+i*.14f)
            val py=h*(.58f-(i%3)*.075f)
            rounded(c,px,py,px+w*.12f,py+h*.08f,10f,
                if(i==level%7) Color.rgb(255,190,90) else Color.rgb(83,92,143))
            rounded(c,px,py-h*.018f,px+w*.12f,py+h*.005f,8f,Color.rgb(160,190,220))
        }
        drawCharacter(c,w*x,h*y,w*.04f,accent(),true)
        text(c,"CHECKPOINT $level",w*.5f,h*.23f,w*.034f)
    }

    private fun drawControls(c: Canvas, w: Float, h: Float) {
        // Left thumb joystick.
        circle(c,w*.17f,h*.855f,w*.105f,Color.argb(155,12,17,35))
        circle(c,w*.17f,h*.855f,w*.080f,Color.argb(100,160,190,220))
        circle(c,w*joystickX,h*joystickY,w*.043f,accent())
        // Right-side buttons.
        rounded(c,w*.70f,h*.765f,w*.96f,h*.855f,22f,Color.rgb(65,73,125))
        text(c,if(isArena) "SKIN" else "LOOK",w*.83f,h*.822f,w*.034f)
        rounded(c,w*.70f,h*.87f,w*.96f,h*.975f,24f,
            if(isArena) Color.rgb(30,145,190) else if(isRace) Color.rgb(220,125,40) else Color.rgb(52,135,104))
        text(c,when {
            isArena -> "BLAST"
            isRace -> "BOOST"
            isPool -> "SHOOT"
            isArchery -> "FIRE"
            isGolf -> "PUTT"
            else -> "JUMP"
        },w*.83f,h*.932f,w*.039f)
        rounded(c,w*.025f,h*.91f,w*.27f,h*.975f,18f,Color.argb(180,17,22,48))
        text(c,"MENU",w*.147f,h*.951f,w*.031f)
        if(isArena) text(c,"ENERGY $ammo/6",w*.50f,h*.94f,w*.028f,Color.rgb(220,245,255))
        if(isRace) text(c,"DRIFT  ${"%.0f".format(drift*100)}%",w*.50f,h*.94f,w*.028f,Color.rgb(255,235,190))
    }

    private fun drawMatchOverlay(c: Canvas, w: Float, h: Float) {
        fill(c,Color.argb(190,7,10,25),0f,0f,w,h)
        rounded(c,w*.12f,h*.34f,w*.88f,h*.65f,30f,Color.rgb(34,42,78))
        text(c,message,w*.5f,h*.46f,w*.055f)
        text(c,if(isRace) "RACE FINISHED" else "MATCH FINISHED",w*.5f,h*.54f,w*.034f,Color.rgb(190,225,255))
        text(c,"Tap MENU to leave",w*.5f,h*.60f,w*.028f)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val w=width.toFloat().coerceAtLeast(1f)
        val h=height.toFloat().coerceAtLeast(1f)
        val nx=(e.x/w).coerceIn(0f,1f)
        val ny=(e.y/h).coerceIn(0f,1f)
        when(e.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                if(ny>.74f && nx<.38f) {
                    draggingStick=true
                    joystickX=nx.coerceIn(.07f,.29f)
                    joystickY=ny.coerceIn(.77f,.94f)
                    val dx=(joystickX-.17f)/.12f
                    val dy=(joystickY-.855f)/.12f
                    if(isRace) {
                        speed=(.35f+abs(dy)*.35f).coerceIn(.25f,.8f)
                        drift=(dx*dx+dy*dy).coerceIn(0f,1f)
                        raceProgress=(raceProgress+speed*.006f).coerceAtMost(1f)
                        if(raceProgress>=1f) finishRace()
                        val now=android.os.SystemClock.uptimeMillis()
                        if(now-lastStateAt>100L) {
                            lastStateAt=now
                            sendState()
                        }
                    } else {
                        x=(x+dx*.012f).coerceIn(.10f,.90f)
                        y=(y+dy*.012f).coerceIn(.27f,.70f)
                        if(isArena) sendState()
                        if(isParkour && x>.82f) nextLevel()
                    }
                } else if(ny in .22f.. .73f) {
                    angle=((.5f-nx)*2f).coerceIn(-1f,1f)
                    power=((.73f-ny)/.5f).coerceIn(0f,1f)
                    draggingAim=true
                }
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                draggingStick=false
                if(nx<.29f && ny>.90f) { back(); return true }
                if((isArena || isRace) && nx>.76f && ny<.15f) {
                    map=(map+1)%mapNames().size
                    message="MAP: ${mapNames()[map]}"
                    sendState()
                } else if(nx>.67f && ny in .75f.. .865f) {
                    skin=(skin+1)%skins.size
                    message="STYLE: ${skinNames[skin]}"
                    sendState()
                } else if(nx>.67f && ny>.865f) {
                    performAction()
                } else if(draggingAim) {
                    performAction()
                    draggingAim=false
                }
                draggingAim=false
                joystickX=.17f; joystickY=.855f
                invalidate()
            }
        }
        return true
    }

    private fun performAction() {
        val now=android.os.SystemClock.uptimeMillis()
        if(now-lastActionAt<280L) return
        lastActionAt=now
        when(mode) {
            "arena" -> fireBlaster()
            "race" -> {
                speed=1f
                raceProgress=(raceProgress+.045f).coerceAtMost(1f)
                message="TURBO BOOST!"
                if(raceProgress>=1f) finishRace()
                sendState()
            }
            "pool" -> {
                score++
                message=if(score%8==0) "8-BALL SUNK!" else "NICE SHOT!"
                sendState()
            }
            "archery" -> {
                val points=(10-abs(angle*8).toInt()-(1-power*3).toInt()).coerceIn(1,10)
                score+=points
                message="BULLSEYE +$points"
                sendState()
            }
            "golf" -> {
                score++
                message=if(score%3==0) "HOLE COMPLETED!" else "PUTT!"
                x=.5f; y=.68f
                if(score%3==0) level++
                sendState()
            }
            "parkour" -> nextLevel()
        }
        invalidate()
    }

    private fun fireBlaster() {
        if(matchOver) return
        if(ammo<=0) {
            ammo=6
            message="ENERGY RECHARGED!"
            return
        }
        ammo--
        localShotId++
        actionFlash=5
        // Cartoon energy-tag hit check: only a close-range arcade score event.
        val distance=kotlin.math.sqrt((x-enemyX)*(x-enemyX)+(y-enemyY)*(y-enemyY))
        if(distance<.25f) {
            score++
            enemyHealth=(enemyHealth-1).coerceAtLeast(0)
            message="ENERGY TAG! +1"
            if(enemyHealth==0) {
                roundsWon++
                message="ROUND $round WON!"
                if(roundsWon>=2) {
                    matchOver=true
                    message="YOU WIN!"
                } else {
                    round++
                    health=3; enemyHealth=3; ammo=6
                    x=.20f; y=.68f; enemyX=.78f; enemyY=.30f
                }
            }
        } else {
            message="ZAP! TRY AGAIN"
        }
        sendState()
    }

    private fun finishRace() {
        if(matchOver) return
        lap=3
        matchOver=true
        message=if(raceProgress>=enemyRaceProgress) "YOU WIN THE RACE!" else "RIVAL WINS!"
        sendState()
    }

    private fun nextLevel() {
        if(matchOver) return
        if(level<20) {
            level++
            score++
            x=.12f; y=.68f
            message="CHECKPOINT CLEARED!"
        } else {
            matchOver=true
            message="ALL 20 LEVELS COMPLETE!"
        }
        sendState()
    }

    private fun sendState() {
        val payload="AR:$mode,$score,$level,$skin,$x,$y,$health,$round,$map,$localShotId,$raceProgress,$lap,$roundsWon"
        send(payload)
    }

    fun onMessage(m: String) {
        if(!m.startsWith("AR:")) return
        val b=m.substring(3).split(",")
        if(b.size<6 || b[0]!=mode) return
        enemyScore=b.getOrNull(1)?.toIntOrNull() ?: enemyScore
        val remoteX=b.getOrNull(4)?.toFloatOrNull() ?: enemyX
        val remoteY=b.getOrNull(5)?.toFloatOrNull() ?: enemyY
        enemyX=remoteX.coerceIn(.05f,.95f)
        enemyY=remoteY.coerceIn(.20f,.75f)
        if(isArena) {
            val remoteHealth=b.getOrNull(6)?.toIntOrNull() ?: enemyHealth
            val remoteRound=b.getOrNull(7)?.toIntOrNull() ?: round
            val remoteMap=b.getOrNull(8)?.toIntOrNull() ?: map
            val shot=b.getOrNull(9)?.toIntOrNull() ?: remoteShotId
            val remoteWins=b.getOrNull(12)?.toIntOrNull() ?: enemyRoundsWon
            enemyHealth=remoteHealth.coerceIn(0,3)
            enemyRoundsWon=remoteWins.coerceIn(0,2)
            if(remoteMap in arenaMaps.indices) map=remoteMap
            if(shot>remoteShotId) {
                remoteShotId=shot
                val d=kotlin.math.sqrt((enemyX-x)*(enemyX-x)+(enemyY-y)*(enemyY-y))
                if(d<.25f) {
                    health=(health-1).coerceAtLeast(0)
                    message="YOU GOT TAGGED!"
                    if(health==0) {
                        enemyRoundsWon++
                        if(enemyRoundsWon>=2) {
                            matchOver=true
                            message="RIVAL WINS!"
                        } else {
                            round=remoteRound+1
                            health=3; enemyHealth=3; ammo=6
                            x=.20f; y=.68f; enemyX=.78f; enemyY=.30f
                        }
                    }
                }
            }
        } else if(isRace) {
            enemyRaceProgress=b.getOrNull(10)?.toFloatOrNull()?.coerceIn(0f,1f) ?: enemyRaceProgress
            if(enemyRaceProgress>=1f && raceProgress<1f) {
                matchOver=true
                message="RIVAL WINS THE RACE!"
            }
            val remoteMap=b.getOrNull(8)?.toIntOrNull() ?: map
            if(remoteMap in raceMaps.indices) map=remoteMap
        }
        invalidate()
    }
}

