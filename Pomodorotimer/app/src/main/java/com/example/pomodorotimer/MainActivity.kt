package com.example.pomodorotimer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.content.ContextCompat
import android.os.Build

import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var tvTime: TextView
    private lateinit var tvStatus: TextView
    private lateinit var btnStart: Button
    private lateinit var btnStop: Button

    private val timerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "TIMER_UPDATE") {
                val timeRemaining = intent.getIntExtra("TIME_REMAINING", 0)
                android.util.Log.d("MainActivity", "Broadcast received, time remaining: $timeRemaining")
                updateTimerUI(timeRemaining)
                tvStatus.text = getString(R.string.status_focusing)
                tvStatus.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.red_primary))
            }
        }
    }

    private var isReceiverRegistered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        tvTime = findViewById(R.id.tv_time)
        tvStatus = findViewById(R.id.tv_status)
        btnStart = findViewById(R.id.btn_start)
        btnStop = findViewById(R.id.btn_stop)

        updateTimerUI(25 * 60)

        btnStart.setOnClickListener {
            if (!isReceiverRegistered) {
                val filter = IntentFilter("TIMER_UPDATE")
                ContextCompat.registerReceiver(
                    this,
                    timerReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
                isReceiverRegistered = true
            }

            val serviceIntent = Intent(this, TimerService::class.java)
            serviceIntent.putExtra("DURATION_MINUTES", 25)
            startService(serviceIntent)
            tvStatus.text = getString(R.string.status_focusing)
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.red_primary))
        }

        btnStop.setOnClickListener {
            val serviceIntent = Intent(this, TimerService::class.java)
            stopService(serviceIntent)
            
            if (isReceiverRegistered) {
                unregisterReceiver(timerReceiver)
                isReceiverRegistered = false
            }

            updateTimerUI(25 * 60)
            tvStatus.text = getString(R.string.status_ready)
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.green_status))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isReceiverRegistered) {
            unregisterReceiver(timerReceiver)
            isReceiverRegistered = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Reset UI when returning from FinishActivity
        updateTimerUI(25 * 60)
        tvStatus.text = getString(R.string.status_ready)
        tvStatus.setTextColor(ContextCompat.getColor(this, R.color.green_status))
    }

    private fun updateTimerUI(timeInSeconds: Int) {
        val minutes = timeInSeconds / 60
        val seconds = timeInSeconds % 60
        tvTime.text = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}