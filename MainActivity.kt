package com.nanba.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var statusText: TextView

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true
        if (micGranted) {
            startNanbaService()
        } else {
            statusText.text = "Mic permission வேணும் — Settings-ல Allow பண்ணுங்க."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        setContentView(R.layout.activity_main)

        statusText = findViewById(R.id.statusText)
        findViewById<Button>(R.id.startServiceBtn).setOnClickListener {
            requestPermissionsAndStart()
        }
        findViewById<Button>(R.id.stopServiceBtn).setOnClickListener {
            stopService(Intent(this, NanbaVoiceService::class.java))
            statusText.text = "Nanba Service நிறுத்தப்பட்டது."
        }
    }

    private fun requestPermissionsAndStart() {
        val needed = mutableListOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.SEND_SMS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            startNanbaService()
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    private fun startNanbaService() {
        val intent = Intent(this, NanbaVoiceService::class.java)
        ContextCompat.startForegroundService(this, intent)
        statusText.text = "Nanba ON! Phone lock-ல இருந்தாலும் 'Nanba call Appa' ன்னு கூப்பிட்டுப் பாருங்க."
    }
}
