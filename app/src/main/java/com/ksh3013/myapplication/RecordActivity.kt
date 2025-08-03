package com.ksh3013.myapplication

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class RecordActivity : AppCompatActivity() {

    private lateinit var recorder: MediaRecorder
    private var isRecording = false
    private lateinit var timerTextView: TextView
    private lateinit var quitButton: Button
    private var timerHandler = Handler(Looper.getMainLooper())
    private var secondsElapsed = 0

    private val permissions = arrayOf(
        Manifest.permission.RECORD_AUDIO
    )
    private val PERMISSION_CODE = 100
    private lateinit var outputFilePath: String

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_record)

        timerTextView = findViewById(R.id.textView_timer)
        quitButton = findViewById(R.id.quitButton)

        quitButton.setOnClickListener {
            stopRecording()
            val intent = Intent(this, NamingActivity::class.java)
            intent.putExtra("recordedFile", outputFilePath)
            startActivity(intent)
            finish()
        }

        checkPermissionsAndStartRecording()
    }

    private fun checkPermissionsAndStartRecording() {
        if (permissions.all {
                ContextCompat.checkSelfPermission(this, it) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }) {
            startRecording()
        } else {
            ActivityCompat.requestPermissions(this, permissions, PERMISSION_CODE)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_CODE && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startRecording()
        } else {
            Toast.makeText(this, "오디오 녹음 권한이 필요합니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun startRecording() {
        try {
            val fileName = "recorded_audio_${System.currentTimeMillis()}.m4a"
            outputFilePath = "${externalCacheDir?.absolutePath}/$fileName"

            recorder = MediaRecorder().apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128000)
                setAudioSamplingRate(44100)
                setOutputFile(outputFilePath)
                prepare()
                start()
            }

            isRecording = true
            startTimer()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "녹음 시작 실패: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun startTimer() {
        secondsElapsed = 0
        timerHandler.post(object : Runnable {
            override fun run() {
                val minutes = secondsElapsed / 60
                val seconds = secondsElapsed % 60
                timerTextView.text = String.format("%02d:%02d", minutes, seconds)
                secondsElapsed++
                if (isRecording) {
                    timerHandler.postDelayed(this, 1000)
                }
            }
        })
    }

    private fun stopRecording() {
        if (isRecording) {
            try {
                recorder.stop()
                recorder.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            isRecording = false
            timerHandler.removeCallbacksAndMessages(null)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopRecording()
    }
}
