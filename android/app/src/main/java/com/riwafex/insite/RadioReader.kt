package com.riwafex.insite

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.telephony.CellIdentityNr
import android.telephony.CellInfo
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellSignalStrengthNr
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Polls serving and neighbour cells for every active SIM once a second and keeps the
 * latest snapshot as JSON:
 * {ts, lat, lon, sims:[{slot, carrier, mcc, mnc, cells:[{reg, tech, earfcn, pci, ci, tac, bw,
 *   rsrp, rsrq, sinr, rssi, cqi, ta}]}]}
 * Values the modem does not report are null.
 */
class RadioReader(private val ctx: Context) {

    private val tm: TelephonyManager? = ctx.getSystemService(TelephonyManager::class.java)
    private val sm: SubscriptionManager? = ctx.getSystemService(SubscriptionManager::class.java)
    private val lm: LocationManager? = ctx.getSystemService(LocationManager::class.java)
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private val cells = HashMap<Int, List<CellInfo>>()
    private val subs = HashMap<Int, SubscriptionInfo>()

    @Volatile
    private var json = "{}"
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            poll()
            if (running) handler.postDelayed(this, 1000)
        }
    }

    fun start() {
        if (running) return
        running = true
        handler.post(tick)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }

    fun snapshot(): String = json

    @SuppressLint("MissingPermission")
    private fun poll() {
        try {
            val list: List<SubscriptionInfo> = try {
                sm?.activeSubscriptionInfoList ?: emptyList()
            } catch (e: SecurityException) {
                emptyList()
            }
            if (list.isEmpty()) {
                tm?.requestCellInfoUpdate(executor, callback(-1))
            } else {
                for (s in list) {
                    synchronized(cells) { subs[s.subscriptionId] = s }
                    tm?.createForSubscriptionId(s.subscriptionId)?.requestCellInfoUpdate(executor, callback(s.subscriptionId))
                }
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun callback(subId: Int) = object : TelephonyManager.CellInfoCallback() {
        override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
            synchronized(cells) { cells[subId] = cellInfo.toList() }
            build()
        }
    }

    @SuppressLint("MissingPermission")
    private fun build() {
        val root = JSONObject()
        root.put("ts", System.currentTimeMillis())
        try {
            val loc = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if (loc != null) {
                root.put("lat", loc.latitude)
                root.put("lon", loc.longitude)
            }
        } catch (_: Exception) {
        }
        val sims = JSONArray()
        synchronized(cells) {
            for ((subId, info) in cells) {
                val s = subs[subId]
                val o = JSONObject()
                o.put("slot", s?.simSlotIndex ?: 0)
                o.put("carrier", s?.carrierName?.toString() ?: (tm?.networkOperatorName ?: ""))
                o.put("mcc", s?.mccString ?: "")
                o.put("mnc", s?.mncString ?: "")
                val arr = JSONArray()
                for (c in info) cellJson(c)?.let { arr.put(it) }
                o.put("cells", arr)
                sims.put(o)
            }
        }
        root.put("sims", sims)
        json = root.toString()
    }

    private fun v(x: Int): Any = if (x == CellInfo.UNAVAILABLE || x == Int.MAX_VALUE) JSONObject.NULL else x
    private fun vl(x: Long): Any = if (x == CellInfo.UNAVAILABLE_LONG || x == Long.MAX_VALUE) JSONObject.NULL else x

    private fun cellJson(c: CellInfo): JSONObject? {
        val o = JSONObject()
        o.put("reg", c.isRegistered)
        when (c) {
            is CellInfoLte -> {
                val id = c.cellIdentity
                val ss = c.cellSignalStrength
                o.put("tech", "LTE")
                o.put("earfcn", v(id.earfcn))
                o.put("pci", v(id.pci))
                o.put("ci", v(id.ci))
                o.put("tac", v(id.tac))
                o.put("bw", v(id.bandwidth))
                o.put("mcc", id.mccString ?: "")
                o.put("mnc", id.mncString ?: "")
                o.put("rsrp", v(ss.rsrp))
                o.put("rsrq", v(ss.rsrq))
                o.put("sinr", v(ss.rssnr))
                o.put("rssi", v(ss.rssi))
                o.put("cqi", v(ss.cqi))
                o.put("ta", v(ss.timingAdvance))
            }
            is CellInfoNr -> {
                val id = c.cellIdentity as CellIdentityNr
                val ss = c.cellSignalStrength as CellSignalStrengthNr
                o.put("tech", "NR")
                o.put("earfcn", v(id.nrarfcn))
                o.put("pci", v(id.pci))
                o.put("ci", vl(id.nci))
                o.put("tac", v(id.tac))
                o.put("mcc", id.mccString ?: "")
                o.put("mnc", id.mncString ?: "")
                o.put("rsrp", v(ss.ssRsrp))
                o.put("rsrq", v(ss.ssRsrq))
                o.put("sinr", v(ss.ssSinr))
            }
            else -> return null
        }
        return o
    }
}
