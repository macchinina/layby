package app.layby

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import app.layby.core.ObdParse
import java.util.UUID

/**
 * 6.0 (experimental): an OBD-II Bluetooth LE adapter with an ELM327 chip (Vgate iCar Pro BLE, Veepeak OBDCheck BLE…),
 * chosen by the user on the phone. While the phone is in the car, Layby asks it the standard readings (engine revs,
 * coolant, throttle, load, fuel level, outside air, battery voltage) and the cockpits show them.
 *
 * Only reading: every command goes through [ObdParse.allowed], so nothing is ever written to the car or cleared.
 * The readings stay on the phone: they are not sent anywhere and not part of the usage statistics.
 * Off until the user picks an adapter (Settings › While driving › OBD adapter).
 */
@SuppressLint("MissingPermission") // every entry point checks [permitted] first
object Obd {
    const val PREF_ADDR = "obd_addr"
    const val PREF_NAME = "obd_name"

    /** The latest readings; null = not given by the car (or not connected). */
    data class Live(
        val connected: Boolean = false, val name: String = "", val status: String = "",
        val rpm: Double? = null, val coolantC: Double? = null, val throttlePct: Double? = null,
        val loadPct: Double? = null, val fuelPct: Double? = null, val airC: Double? = null, val volts: Double? = null,
        val at: Long = 0,
    ) { val any get() = listOf(rpm, coolantC, throttlePct, loadPct, fuelPct, airC, volts).any { it != null } }

    @Volatile var live = Live(); private set
    /** Fresh readings only (an adapter that stopped answering a few seconds ago shows nothing, not old numbers). */
    fun fresh(): Live? = live.takeIf { it.connected && it.any && System.currentTimeMillis() - it.at < 8000 }

    private val thread by lazy { HandlerThread("obd").apply { start() } }
    private val h by lazy { Handler(thread.looper) }
    private var gatt: BluetoothGatt? = null
    private var tx: BluetoothGattCharacteristic? = null
    private val buf = StringBuilder()
    private var waiting: String? = null
    private var queue = ArrayDeque<String>()
    private val fails = HashMap<String, Int>()
    private var wanted = false
    private var appCtx: Context? = null

    fun chosen(c: Context): String? = Prefs.sp(c).getString(PREF_ADDR, null)

    fun permitted(c: Context): Boolean = if (Build.VERSION.SDK_INT >= 31)
        c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
            c.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
    else c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun permissions(): Array<String> = if (Build.VERSION.SDK_INT >= 31)
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private fun adapter(c: Context) = c.getSystemService(BluetoothManager::class.java)?.adapter

    // ---------- finding an adapter (phone settings screen) ----------

    private var scan: ScanCallback? = null

    /** Looks for nearby Bluetooth LE devices for [ms]; [found] gets (name, address) for each named one. */
    fun search(c: Context, ms: Long, found: (String, String) -> Unit, done: () -> Unit) {
        val sc = (if (permitted(c)) adapter(c)?.takeIf { it.isEnabled }?.bluetoothLeScanner else null) ?: run { done(); return }
        stopSearch(c)
        val seen = HashSet<String>()
        val cb = object : ScanCallback() {
            override fun onScanResult(type: Int, r: ScanResult) {
                val name = r.scanRecord?.deviceName ?: try { r.device.name } catch (_: SecurityException) { null } ?: return
                if (seen.add(r.device.address)) Net.main.post { found(name, r.device.address) }
            }
        }
        scan = cb
        try { sc.startScan(cb) } catch (_: Exception) { done(); return }
        Net.main.postDelayed({ stopSearch(c); done() }, ms)
    }

    fun stopSearch(c: Context) {
        val cb = scan ?: return
        scan = null
        try { adapter(c)?.bluetoothLeScanner?.stopScan(cb) } catch (_: Exception) {}
    }

    /** Names that are almost surely an OBD adapter, listed first. */
    fun looksLikeObd(name: String) = Regex("(?i)obd|elm|vlink|vgate|icar|veepeak|obdlink|konnwei|v-?link|ios-vlink").containsMatchIn(name)

    fun choose(c: Context, name: String, address: String) {
        Prefs.sp(c).edit().putString(PREF_ADDR, address).putString(PREF_NAME, name).apply()
        stop(); start(c)
    }

    fun forget(c: Context) { Prefs.sp(c).edit().remove(PREF_ADDR).remove(PREF_NAME).apply(); stop() }

    // ---------- talking to it ----------

    /** Connects to the chosen adapter (car session start, or just chosen). Does nothing without one or permission. */
    fun start(c: Context) {
        val addr = chosen(c) ?: return
        if (!permitted(c)) return
        appCtx = c.applicationContext
        wanted = true
        h.post { connect(addr) }
    }

    fun stop() {
        wanted = false
        h.post {
            h.removeCallbacksAndMessages(null)
            try { gatt?.disconnect(); gatt?.close() } catch (_: Exception) {}
            gatt = null; tx = null; waiting = null; queue.clear(); buf.setLength(0)
            live = Live()
        }
    }

    private fun connect(addr: String) {
        val c = appCtx ?: return
        if (!wanted || gatt != null) return
        val dev: BluetoothDevice = try { adapter(c)?.getRemoteDevice(addr) } catch (_: Exception) { null } ?: return
        live = Live(name = Prefs.sp(c).getString(PREF_NAME, "") ?: "", status = tr("Connecting…"))
        gatt = try {
            if (Build.VERSION.SDK_INT >= 26) dev.connectGatt(c, false, cb, BluetoothDevice.TRANSPORT_LE, BluetoothDevice.PHY_LE_1M_MASK, h)
            else dev.connectGatt(c, false, cb, BluetoothDevice.TRANSPORT_LE)
        } catch (_: Exception) { null }
        // Not there (engine off, adapter asleep): try again in a while, quietly.
        h.postDelayed({ if (wanted && tx == null) { retry() } }, 20_000)
    }

    private fun retry() {
        try { gatt?.close() } catch (_: Exception) {}
        gatt = null; tx = null
        val c = appCtx ?: return
        if (wanted) chosen(c)?.let { a -> h.postDelayed({ connect(a) }, 10_000) }
    }

    private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private val cb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) {
            if (state == BluetoothProfile.STATE_CONNECTED) { g.requestMtu(185); h.postDelayed({ g.discoverServices() }, 300) }
            else if (state == BluetoothProfile.STATE_DISCONNECTED) { live = live.copy(connected = false, status = tr("Not connected")); retry() }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            // The adapter's serial line: a characteristic we can write to and one that notifies (often FFF1/FFF2 or FFE1).
            var write: BluetoothGattCharacteristic? = null; var notify: BluetoothGattCharacteristic? = null
            for (s in g.services.sortedByDescending { it.uuid.toString().startsWith("0000fff0") || it.uuid.toString().startsWith("0000ffe0") }) {
                val w = s.characteristics.firstOrNull { it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 }
                val n = s.characteristics.firstOrNull { it.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0 }
                if (w != null && n != null && !s.uuid.toString().startsWith("00001800") && !s.uuid.toString().startsWith("00001801")) { write = w; notify = n; break }
            }
            if (write == null || notify == null) { live = live.copy(status = tr("This adapter isn't a Bluetooth LE OBD adapter")); return }
            g.setCharacteristicNotification(notify, true)
            notify.getDescriptor(CCCD)?.let { d ->
                val v = if (notify.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, v) else { @Suppress("DEPRECATION") run { d.value = v; g.writeDescriptor(d) } }
            }
            tx = write
            live = live.copy(connected = true, status = tr("Connected"))
            queue = ArrayDeque(ObdParse.INIT); fails.clear()
            h.postDelayed({ next() }, 400)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION") got(ch.value)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, ch: BluetoothGattCharacteristic, value: ByteArray) = got(value)
    }

    private fun got(bytes: ByteArray?) {
        bytes ?: return
        h.post {
            buf.append(String(bytes, Charsets.US_ASCII))
            if ('>' in buf) { val r = buf.toString(); buf.setLength(0); answered(r) }
        }
    }

    private val timeout = Runnable { val w = waiting; if (w != null) answered("NO DATA") }

    private fun send(cmd: String) {
        val g = gatt ?: return; val t = tx ?: return
        if (!ObdParse.allowed(cmd)) { next(); return } // never sent: only readings
        waiting = cmd
        val data = (cmd + "\r").toByteArray(Charsets.US_ASCII)
        try {
            if (Build.VERSION.SDK_INT >= 33) g.writeCharacteristic(t, data,
                if (t.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE else BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
            else @Suppress("DEPRECATION") run { t.value = data; g.writeCharacteristic(t) }
        } catch (_: Exception) {}
        // ATZ resets the chip and the first reading looks for the car's protocol: both can take a few seconds.
        h.postDelayed(timeout, if (cmd == "ATZ" || cmd == "0100" || (cmd.startsWith("01") && live.at == 0L)) 6000 else 1500)
    }

    private fun answered(r: String) {
        h.removeCallbacks(timeout)
        val cmd = waiting ?: return
        waiting = null
        if (cmd.startsWith("01") && cmd.length == 4) {
            val pid = cmd.substring(2)
            val v = ObdParse.value(pid, r)
            if (v == null && ObdParse.unsupported(r)) fails[pid] = (fails[pid] ?: 0) + 1
            if (v != null) { fails[pid] = 0; put(pid, v.v) }
        } else if (cmd == "ATRV") ObdParse.volts(r)?.let { live = live.copy(volts = it, at = System.currentTimeMillis()) }
        next()
    }

    private fun put(pid: String, v: Double) {
        val l = live
        live = when (pid) {
            "0C" -> l.copy(rpm = v); "05" -> l.copy(coolantC = v); "11" -> l.copy(throttlePct = v)
            "04" -> l.copy(loadPct = v); "2F" -> l.copy(fuelPct = v); "46" -> l.copy(airC = v); else -> l
        }.copy(at = System.currentTimeMillis(), status = tr("Reading the car"))
    }

    private var round = 0
    private fun next() {
        if (!wanted || gatt == null) return
        if (queue.isEmpty()) {
            round++
            // Revs every time (they move fast); the slow ones and the voltage every few rounds.
            val slow = round % 4 == 0
            val list = ArrayList<String>()
            list += "010C"
            if (round % 2 == 0) list += "0111"
            if (slow) { list += listOf("0105", "0104", "012F", "0146"); list += "ATRV" }
            queue = ArrayDeque(list.filter { !it.startsWith("01") || (fails[it.substring(2)] ?: 0) < 3 })
            if (queue.isEmpty()) queue.add("ATRV")
            h.postDelayed({ queue.removeFirstOrNull()?.let { send(it) } }, if (round % 2 == 0) 250 else 150)
            return
        }
        send(queue.removeFirst())
    }
}
