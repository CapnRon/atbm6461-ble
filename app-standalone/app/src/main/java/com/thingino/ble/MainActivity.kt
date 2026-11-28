package com.thingino.ble

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var ssid: EditText
    private lateinit var psk: EditText
    private lateinit var status: TextView
    private var provisioner: AtbmBleProvisioner? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = "Thingino BLE setup (ATBM6461)\n\n" +
                "Provision a factory-fresh camera over Bluetooth LE.\n" +
                "The camera must be in setup mode (Wi-Fi stopped, " +
                "advertising service 0xFAC1 as \"AltoBeam\")."
            textSize = 16f
        })

        ssid = EditText(this).apply {
            hint = "Wi-Fi SSID"
            inputType = InputType.TYPE_CLASS_TEXT
        }
        root.addView(ssid)

        psk = EditText(this).apply {
            hint = "Wi-Fi password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        root.addView(psk)

        root.addView(Button(this).apply {
            text = "Provision over BLE"
            setOnClickListener { onProvisionClick() }
        })

        status = TextView(this).apply {
            text = "idle"
            gravity = Gravity.START
            setPadding(0, pad, 0, 0)
        }
        root.addView(status)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun onProvisionClick() {
        val missing = requiredPermissions().filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 1)
            return
        }
        startProvisioning()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {
            startProvisioning()
        } else if (requestCode == 1) {
            status.text = "Bluetooth permission is required"
        }
    }

    private fun startProvisioning() {
        val adapter = getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter == null) {
            status.text = "no Bluetooth adapter"
            return
        }
        if (!adapter.isEnabled) {
            startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            status.text = "enable Bluetooth, then press again"
            return
        }
        val s = ssid.text.toString().trim()
        if (s.isEmpty()) {
            status.text = "SSID is required"
            return
        }
        status.text = "starting\u2026"
        provisioner = AtbmBleProvisioner(this).also {
            it.start(s, psk.text.toString(), "en", "US",
                object : AtbmBleProvisioner.Listener {
                    override fun onStatus(message: String) {
                        runOnUiThread { status.text = message }
                    }

                    override fun onResult(success: Boolean, message: String) {
                        runOnUiThread {
                            status.text = (if (success) "\u2713 " else "\u2717 ") + message
                        }
                    }
                })
        }
    }
}
