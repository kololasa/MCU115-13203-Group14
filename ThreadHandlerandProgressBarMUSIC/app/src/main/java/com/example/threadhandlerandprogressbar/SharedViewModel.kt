package com.example.threadhandlerandprogressbar

import android.app.Application
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

class SharedViewModel(application: Application) : AndroidViewModel(application) {
    private val handler = Handler(Looper.getMainLooper())
    private var workerThread: Thread? = null
    private var mediaPlayer: MediaPlayer? = null
    
    // Status states: IDLE, PREPARING, WORKING, FINISHED, CANCELLED
    private val _status = MutableLiveData<String>("IDLE")
    val status: LiveData<String> = _status
    
    private val _progress = MutableLiveData<Int>(0)
    val progress: LiveData<Int> = _progress
    
    fun startWork() {
        if (workerThread?.isAlive == true || (mediaPlayer != null && mediaPlayer!!.isPlaying)) return
        
        _status.value = "PREPARING"
        _progress.value = 0
        
        // 載入音樂資源
        mediaPlayer = MediaPlayer.create(getApplication(), R.raw.background_music)
        mediaPlayer?.setOnCompletionListener {
            _status.value = "FINISHED"
            _progress.value = 100
            workerThread?.interrupt()
            mediaPlayer?.release()
            mediaPlayer = null
        }
        
        mediaPlayer?.start()
        _status.value = "WORKING"
        
        workerThread = Thread {
            // 固定任務總時間，例如 10 秒
            val taskDurationMs = 10000L
            val startTimeMs = System.currentTimeMillis()

            while (true) {
                if (Thread.currentThread().isInterrupted) {
                    handler.post { 
                        if (_status.value != "FINISHED") {
                            _status.value = "CANCELLED" 
                        }
                    }
                    return@Thread
                }
                
                try {
                    val mp = mediaPlayer
                    if (mp != null && mp.isPlaying) {
                        val elapsedTime = System.currentTimeMillis() - startTimeMs
                        val percent = (elapsedTime * 100 / taskDurationMs).toInt()
                        
                        // 確保進度不超過 100
                        val displayPercent = if (percent > 100) 100 else percent
                        handler.post { _progress.value = displayPercent }
                        
                        // 當進度達到 100 時，提早結束音樂並將狀態設為 FINISHED
                        if (displayPercent >= 100) {
                            handler.post {
                                if (mp.isPlaying) {
                                    mp.stop()
                                }
                                mp.release()
                                mediaPlayer = null
                                _status.value = "FINISHED"
                                _progress.value = 100
                            }
                            break
                        }
                    } else if (mp == null) {
                        // 音樂被取消
                        break
                    }
                    Thread.sleep(50) // 每 50 毫秒更新一次 UI
                } catch (e: InterruptedException) {
                    handler.post { 
                        if (_status.value != "FINISHED") {
                            _status.value = "CANCELLED" 
                        }
                    }
                    return@Thread
                } catch (e: Exception) {
                    break
                }
            }
        }
        workerThread?.start()
    }
    
    fun cancelWork() {
        workerThread?.interrupt()
        
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer!!.isPlaying) {
                    mediaPlayer!!.stop()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
            mediaPlayer?.release()
            mediaPlayer = null
            
            if (_status.value != "FINISHED") {
                _status.value = "CANCELLED"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        workerThread?.interrupt()
        mediaPlayer?.release()
        mediaPlayer = null
    }
}
