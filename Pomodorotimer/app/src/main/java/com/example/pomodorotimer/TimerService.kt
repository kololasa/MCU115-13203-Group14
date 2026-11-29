package com.example.pomodorotimer

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.widget.Toast
import android.util.Log

class TimerService : Service() {

    private var isRunning = false
    private var timeRemaining = 25 * 60 // 25 minutes in seconds
    private var timerThread: Thread? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_ON) {
                val mins = timeRemaining / 60
                Toast.makeText(context, "Focus Reminder: $mins mins remaining!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        registerReceiver(screenReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("TimerService", "onStartCommand called, isRunning: $isRunning")
        if (!isRunning) {
            val durationMins = intent?.getIntExtra("DURATION_MINUTES", 25) ?: 25
            timeRemaining = durationMins * 60
            isRunning = true
            startTimer()
        }
        return START_NOT_STICKY
    }

    private fun startTimer() {
        Log.d("TimerService", "startTimer called, timeRemaining: $timeRemaining")
        timerThread = Thread {
            while (isRunning && timeRemaining > 0) {
                try {
                    Thread.sleep(1000)
                    timeRemaining--
                    Log.d("TimerService", "Tick... timeRemaining: $timeRemaining")
                    sendUpdateBroadcast()
                } catch (e: InterruptedException) {
                    Log.e("TimerService", "Thread interrupted")
                    break
                }
            }

            if (timeRemaining <= 0 && isRunning) {
                isRunning = false
                launchFinishActivity()
                stopSelf()
            }
        }
        timerThread?.start()
    }

    private fun sendUpdateBroadcast() {
        val intent = Intent("TIMER_UPDATE")
        intent.putExtra("TIME_REMAINING", timeRemaining)
        intent.setPackage(packageName)
        sendBroadcast(intent)
        Log.d("TimerService", "Broadcast sent, time remaining: $timeRemaining")
    }

    private fun launchFinishActivity() {
        val intent = Intent(this, FinishActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        timerThread?.interrupt()
        unregisterReceiver(screenReceiver)
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}